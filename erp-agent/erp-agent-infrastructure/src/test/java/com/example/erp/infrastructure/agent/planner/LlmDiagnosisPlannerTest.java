package com.example.erp.infrastructure.agent.planner;

import com.example.erp.application.agent.port.DiagnosisPlanner.DiagnosisPlan;
import com.example.erp.domain.agent.diagnosis.DiagnosisIntent;
import com.example.erp.domain.agent.diagnosis.DiagnosisTool;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模型版规划器治理测试：正常选工具、空问题短路、失败 / 非法输出 / token 超预算时的规则版降级。
 */
class LlmDiagnosisPlannerTest {

    private static final long TOKEN_BUDGET = 2000;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void should_use_model_tools_when_model_returns_valid_json() {
        LlmDiagnosisPlanner planner = plannerReturning(
                "{\"intent\":\"DELIVERY_DIAGNOSIS\",\"tools\":[\"queryLogistics\"],\"reason\":\"物流\"}", 300);

        DiagnosisPlan plan = planner.plan("物流到哪了", "PO-002");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.DELIVERY_DIAGNOSIS);
        assertThat(plan.tools()).containsExactly(DiagnosisTool.LOGISTICS);
    }

    @Test
    void should_return_out_of_scope_when_model_says_unrelated() {
        LlmDiagnosisPlanner planner = plannerReturning(
                "{\"intent\":\"OUT_OF_SCOPE\",\"tools\":[],\"reason\":\"无关\"}", 300);

        DiagnosisPlan plan = planner.plan("今天天气怎么样", "PO-002");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.OUT_OF_SCOPE);
        assertThat(plan.tools()).isEmpty();
    }

    @Test
    void should_use_all_tools_without_calling_model_when_question_is_blank() {
        AtomicInteger calls = new AtomicInteger();
        ChatModel model = new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest chatRequest) {
                calls.incrementAndGet();
                return response("{\"intent\":\"OUT_OF_SCOPE\",\"tools\":[]}", 100);
            }
        };
        LlmDiagnosisPlanner planner = new LlmDiagnosisPlanner(model, objectMapper, TOKEN_BUDGET);

        DiagnosisPlan plan = planner.plan("  ", "PO-109");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.DELIVERY_DIAGNOSIS);
        assertThat(plan.tools()).containsExactlyInAnyOrder(DiagnosisTool.values());
        assertThat(calls).hasValue(0);
    }

    @Test
    void should_fallback_to_rule_planner_when_model_throws() {
        ChatModel failingModel = new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest chatRequest) {
                throw new RuntimeException("模拟模型 500");
            }
        };
        LlmDiagnosisPlanner planner = new LlmDiagnosisPlanner(failingModel, objectMapper, TOKEN_BUDGET);

        DiagnosisPlan related = planner.plan("PO-001 到货了吗", "PO-001");
        DiagnosisPlan unrelated = planner.plan("帮我写一首诗", "PO-001");

        assertThat(related.intent()).isEqualTo(DiagnosisIntent.DELIVERY_DIAGNOSIS);
        assertThat(related.tools()).containsExactlyInAnyOrder(DiagnosisTool.values());
        assertThat(unrelated.intent()).isEqualTo(DiagnosisIntent.OUT_OF_SCOPE);
        assertThat(unrelated.tools()).isEmpty();
    }

    @Test
    void should_fallback_to_rule_planner_when_model_returns_invalid_json() {
        LlmDiagnosisPlanner planner = plannerReturning("这不是 JSON", 300);

        DiagnosisPlan plan = planner.plan("PO-001 到货了吗", "PO-001");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.DELIVERY_DIAGNOSIS);
        assertThat(plan.tools()).containsExactlyInAnyOrder(DiagnosisTool.values());
    }

    @Test
    void should_fallback_to_rule_planner_when_token_budget_exceeded() {
        LlmDiagnosisPlanner planner = plannerReturning(
                "{\"intent\":\"OUT_OF_SCOPE\",\"tools\":[],\"reason\":\"无关\"}", 5000);

        DiagnosisPlan plan = planner.plan("PO-001 到货了吗", "PO-001");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.DELIVERY_DIAGNOSIS);
        assertThat(plan.tools()).containsExactlyInAnyOrder(DiagnosisTool.values());
    }

    @Test
    void should_use_all_tools_when_model_returns_empty_tools() {
        LlmDiagnosisPlanner planner = plannerReturning(
                "{\"intent\":\"DELIVERY_DIAGNOSIS\",\"tools\":[],\"reason\":\"不确定\"}", 300);

        DiagnosisPlan plan = planner.plan("PO-001 到货了吗", "PO-001");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.DELIVERY_DIAGNOSIS);
        assertThat(plan.tools()).containsExactlyInAnyOrder(DiagnosisTool.values());
    }

    private LlmDiagnosisPlanner plannerReturning(String text, int totalTokens) {
        ChatModel model = new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest chatRequest) {
                return response(text, totalTokens);
            }
        };
        return new LlmDiagnosisPlanner(model, objectMapper, TOKEN_BUDGET);
    }

    private static ChatResponse response(String text, int totalTokens) {
        return ChatResponse.builder()
                .aiMessage(AiMessage.from(text))
                .tokenUsage(new TokenUsage(100, 50, totalTokens))
                .build();
    }
}
