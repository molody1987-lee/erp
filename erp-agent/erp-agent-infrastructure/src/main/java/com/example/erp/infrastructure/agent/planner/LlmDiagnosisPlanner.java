package com.example.erp.infrastructure.agent.planner;

import com.example.erp.application.agent.port.DiagnosisPlanner;
import com.example.erp.domain.agent.diagnosis.DiagnosisIntent;
import com.example.erp.domain.agent.diagnosis.DiagnosisTool;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import lombok.extern.slf4j.Slf4j;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 模型版诊断规划器：让模型判断意图并选择工具。
 *
 * 只负责“分类 + 选工具”，根因判断与证据门禁仍由确定性规则完成。
 * 模型失败（超时 / 5xx / 非法 JSON）、token 超出预算、或选中空工具集时，自动降级为规则版规划器，
 * 保证诊断不中断。
 */
@Slf4j
public class LlmDiagnosisPlanner implements DiagnosisPlanner {

    /** 提示词版本：修改 SYSTEM_PROMPT_TEXT 时必须同步递增，便于评测按版本对比 */
    public static final String PROMPT_VERSION = "v2";

    /**
     * 固定角色与输出格式放在系统提示词中，与用户输入隔离，降低提示注入风险。
     * 单独抽成文本常量，便于原样落日志排查「模型为什么选错工具」。
     */
    private static final String SYSTEM_PROMPT_TEXT = """
            你是 ERP 到货异常诊断的路由器。只做两件事：
            1) 判断用户问题是否与“订单到货异常诊断”相关（订单、物流、仓库入库、供应商履约）；
            2) 从下列工具中选择需要调用的工具。
            可用工具：
            - queryOrderStatus：订单状态
            - queryLogistics：物流节点
            - queryWarehouseOperation：仓库作业/入库状态
            - querySupplier：供应商履约状态

            选工具规则（按问题关注点）：
            - 询问“是否到货 / 是否签收 / 货到哪了”：必须查全部四个工具。
              原因：确认到货要求「物流到仓 + 仓库已入库 + 供应商履约正常」三项同时成立，
              缺任一项都无法判定，只能报证据缺口。
            - 询问“为什么没发货 / 订单状态”：queryOrderStatus + queryLogistics + querySupplier
            - 询问“物流 / 运输 / 快递在哪”：queryLogistics
            - 询问“仓库 / 入库 / 拒收”：queryWarehouseOperation
            - 询问“供应商 / 缺货”：querySupplier
            - 用户问题为空 / 未提供 / 无法判断用户关注点时：返回全部四个工具（宁可多查，不可漏查）

            只输出 JSON，不要 Markdown，不要解释：
            {"intent":"DELIVERY_DIAGNOSIS|OUT_OF_SCOPE","tools":["queryOrderStatus"],"reason":"..."}
            """;

    private static final SystemMessage SYSTEM_MESSAGE = SystemMessage.from(SYSTEM_PROMPT_TEXT);

    private final ChatModel chatModel;
    private final ObjectMapper objectMapper;
    private final long tokenBudget;
    private final RuleBasedDiagnosisPlanner fallbackPlanner = new RuleBasedDiagnosisPlanner();

    public LlmDiagnosisPlanner(ChatModel chatModel, ObjectMapper objectMapper, long tokenBudget) {
        this.chatModel = chatModel;
        this.objectMapper = objectMapper;
        this.tokenBudget = tokenBudget;
    }

    @Override
    public DiagnosisPlan plan(String question, String orderNo) {
        if (question == null || question.isBlank()) {
            // 空问题没有可路由的信息：直接按规则版全量查询，避免模型随机判成越界
            return fallbackPlanner.plan(question, orderNo);
        }
        String userPrompt = buildUserPrompt(question, orderNo);
        // prompt 原样落日志：模型选错工具时，看不到输入就无法判断是提示词问题还是模型问题
        log.info("agent.llm.prompt orderNo={} systemPrompt={} userPrompt={}",
                orderNo, oneLine(SYSTEM_PROMPT_TEXT), oneLine(userPrompt));

        long startedAt = System.nanoTime();
        try {
            ChatResponse response = chatModel.chat(List.of(
                    SYSTEM_MESSAGE,
                    UserMessage.from(userPrompt)));
            long costMs = elapsedMs(startedAt);
            logTokens(orderNo, response);

            if (exceedsBudget(response)) {
                log.warn("agent.llm orderNo={} costMs={} fallback=rule reason=token-budget budget={} totalTokens={}",
                        orderNo, costMs, tokenBudget, totalTokens(response));
                return fallbackPlanner.plan(question, orderNo);
            }

            String text = response.aiMessage() == null ? "" : response.aiMessage().text();
            // 原始输出先落日志再解析：能区分「模型没返回 JSON」与「JSON 字段不合法」两类失败
            log.info("agent.llm.response orderNo={} costMs={} raw={}",
                    orderNo, costMs, oneLine(text));

            PlanJson plan = objectMapper.readValue(extractJson(text), PlanJson.class);

            DiagnosisIntent intent = "OUT_OF_SCOPE".equalsIgnoreCase(plan.intent())
                    ? DiagnosisIntent.OUT_OF_SCOPE
                    : DiagnosisIntent.DELIVERY_DIAGNOSIS;
            Set<DiagnosisTool> tools = toTools(plan.tools());

            if (intent == DiagnosisIntent.OUT_OF_SCOPE) {
                tools = EnumSet.noneOf(DiagnosisTool.class);
            } else if (tools.isEmpty()) {
                // 模型没给出可用工具时，退回全量工具，避免“什么都不查”
                tools = EnumSet.allOf(DiagnosisTool.class);
            }

            log.info("agent.llm orderNo={} intent={} tools={} reason={} costMs={}",
                    orderNo, intent, tools, plan.reason(), costMs);
            return new DiagnosisPlan(intent, tools, orderNo);
        } catch (Exception e) {
            log.warn("agent.llm orderNo={} costMs={} fallback=rule error={}",
                    orderNo, elapsedMs(startedAt), e.toString());
            return fallbackPlanner.plan(question, orderNo);
        }
    }

    private boolean exceedsBudget(ChatResponse response) {
        if (response.tokenUsage() == null || response.tokenUsage().totalTokenCount() == null) {
            return false;
        }
        return response.tokenUsage().totalTokenCount() > tokenBudget;
    }

    private static Integer totalTokens(ChatResponse response) {
        return response.tokenUsage() == null ? null : response.tokenUsage().totalTokenCount();
    }

    /**
     * 日志统一按 key=value 单行输出，换行必须转义，否则一条记录会被拆成多行无法检索。
     */
    private static String oneLine(String text) {
        return text == null ? "" : text.replace("\r", "").replace("\n", "\\n");
    }

    private static long elapsedMs(long startedAtNanos) {
        return (System.nanoTime() - startedAtNanos) / 1_000_000;
    }

    private static Set<DiagnosisTool> toTools(List<String> toolNames) {
        Set<DiagnosisTool> tools = EnumSet.noneOf(DiagnosisTool.class);
        if (toolNames == null) {
            return tools;
        }
        toolNames.stream()
                .map(DiagnosisTool::fromToolName)
                .flatMap(Optional::stream)
                .forEach(tools::add);
        return tools;
    }

    private static void logTokens(String orderNo, ChatResponse response) {
        if (response.tokenUsage() == null) {
            log.info("agent.llm orderNo={} tokenUsage=unavailable", orderNo);
            return;
        }
        log.info("agent.llm orderNo={} inputTokens={} outputTokens={} totalTokens={}",
                orderNo,
                response.tokenUsage().inputTokenCount(),
                response.tokenUsage().outputTokenCount(),
                response.tokenUsage().totalTokenCount());
    }

    private static String extractJson(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("模型未返回 JSON");
        }
        return text.substring(start, end + 1);
    }

    /**
     * 用户提示词只承载本次调用的数据，指令部分统一放在系统提示词中。
     */
    private static String buildUserPrompt(String question, String orderNo) {
        return """
                订单号：%s
                用户问题：%s
                """.formatted(
                orderNo == null ? "未提供" : orderNo,
                question == null ? "" : question);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PlanJson(String intent, List<String> tools, String reason) {
    }
}
