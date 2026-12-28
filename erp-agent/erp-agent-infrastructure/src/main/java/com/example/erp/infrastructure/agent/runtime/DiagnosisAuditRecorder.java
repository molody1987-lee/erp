package com.example.erp.infrastructure.agent.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * 诊断审计落盘：每次诊断追加一行 JSON 到 {@code erp.agent.audit.file}，按 traceId 可检索回放。
 *
 * <p>写失败只记录告警，不得影响诊断主链路。
 */
@Slf4j
@Component
public class DiagnosisAuditRecorder {

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final Path file;

    public DiagnosisAuditRecorder(
            ObjectMapper objectMapper,
            @Value("${erp.agent.audit.enabled:true}") boolean enabled,
            @Value("${erp.agent.audit.file:logs/agent-diagnosis.jsonl}") String file) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.file = Path.of(file);
    }

    public void record(DiagnosisAuditRecord record) {
        if (!enabled) {
            return;
        }
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            String line = objectMapper.writeValueAsString(record) + System.lineSeparator();
            synchronized (this) {
                Files.writeString(file, line, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        } catch (Exception e) {
            // 审计失败不影响诊断结果返回
            log.warn("agent.audit orderNo={} traceId={} write failed: {}",
                    record.orderNo(), record.traceId(), e.toString());
        }
    }
}
