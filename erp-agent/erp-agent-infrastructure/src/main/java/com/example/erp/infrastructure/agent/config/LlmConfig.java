package com.example.erp.infrastructure.agent.config;

import com.example.erp.application.agent.port.DiagnosisPlanner;
import com.example.erp.infrastructure.agent.planner.LlmDiagnosisPlanner;
import com.example.erp.infrastructure.agent.planner.RuleBasedDiagnosisPlanner;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * 模型装配：配置了 API Key 才创建 ChatModel，否则使用规则版规划器。
 */
@Configuration
public class LlmConfig {

    @Bean
    @ConditionalOnProperty(name = "erp.agent.llm.enabled", havingValue = "true")
    @ConditionalOnExpression("'${erp.agent.llm.api-key:}' != ''")
    public ChatModel chatModel(
            @Value("${erp.agent.llm.api-key}") String apiKey,
            @Value("${erp.agent.llm.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${erp.agent.llm.model-name:gpt-4o-mini}") String modelName,
            @Value("${erp.agent.llm.timeout:10s}") Duration timeout) {
        return OpenAiChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .modelName(modelName)
                .temperature(0.0)
                .timeout(timeout)
                .build();
    }

    @Bean
    public DiagnosisPlanner diagnosisPlanner(ObjectProvider<ChatModel> chatModelProvider,
                                             ObjectMapper objectMapper) {
        ChatModel chatModel = chatModelProvider.getIfAvailable();
        return chatModel == null
                ? new RuleBasedDiagnosisPlanner()
                : new LlmDiagnosisPlanner(chatModel, objectMapper);
    }
}
