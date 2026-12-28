package com.example.erp.infrastructure.agent.runtime;

import com.example.erp.application.agent.port.AgentRuntimeInfoPort;
import com.example.erp.application.agent.port.DiagnosisPlanner;
import com.example.erp.infrastructure.agent.planner.LlmDiagnosisPlanner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 运行时装配信息实现：读取实际装配的 Bean，而不是复述配置项。
 *
 * 配置默认值、环境变量、IDE 注入之间可能存在差异，只有 Bean 类型才是事实。
 */
@Component
public class AgentRuntimeInfoAdapter implements AgentRuntimeInfoPort {

    private final DiagnosisPlanner planner;
    private final String dataSource;
    private final String modelName;

    public AgentRuntimeInfoAdapter(
            DiagnosisPlanner planner,
            @Value("${erp.agent.data-source:mcp}") String dataSource,
            @Value("${erp.agent.llm.model-name:}") String modelName) {
        this.planner = planner;
        this.dataSource = dataSource;
        this.modelName = modelName;
    }

    @Override
    public RuntimeInfo current() {
        boolean llm = planner instanceof LlmDiagnosisPlanner;
        return new RuntimeInfo(
                llm ? "llm" : "rule",
                planner.getClass().getSimpleName(),
                dataSource,
                llm ? modelName : null,
                llm ? LlmDiagnosisPlanner.PROMPT_VERSION : null);
    }
}
