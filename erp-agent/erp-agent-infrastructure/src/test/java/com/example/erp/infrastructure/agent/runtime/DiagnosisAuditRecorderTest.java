package com.example.erp.infrastructure.agent.runtime;

import com.example.erp.application.agent.port.DeliveryDiagnosisPort.EvidenceItem;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort.NodeMetric;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class DiagnosisAuditRecorderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @TempDir
    Path tempDir;

    @Test
    void should_append_one_json_line_per_diagnosis() throws Exception {
        Path file = tempDir.resolve("audit/agent-diagnosis.jsonl");
        DiagnosisAuditRecorder recorder = new DiagnosisAuditRecorder(objectMapper, true, file.toString());

        recorder.record(record("trace-1", "PO-109"));
        recorder.record(record("trace-2", "PO-104"));

        List<String> lines = Files.readAllLines(file);
        assertThat(lines).hasSize(2);

        JsonNode first = objectMapper.readTree(lines.getFirst());
        assertThat(first.path("traceId").asText()).isEqualTo("trace-1");
        assertThat(first.path("orderNo").asText()).isEqualTo("PO-109");
        assertThat(first.path("planner").asText()).isEqualTo("rule");
        assertThat(first.path("rootCause").asText()).isEqualTo("NO_ANOMALY");
        assertThat(first.path("control").asText()).isEqualTo("AUTO");
        assertThat(first.path("evidence")).hasSize(1);
        assertThat(first.path("durationMs").asLong()).isEqualTo(9);
        assertThat(first.path("tokensEstimated").asLong()).isEqualTo(20);
        assertThat(objectMapper.readTree(lines.get(1)).path("traceId").asText()).isEqualTo("trace-2");
    }

    @Test
    void should_not_write_when_disabled() {
        Path file = tempDir.resolve("agent-diagnosis.jsonl");
        DiagnosisAuditRecorder recorder = new DiagnosisAuditRecorder(objectMapper, false, file.toString());

        recorder.record(record("trace-1", "PO-109"));

        assertThat(file).doesNotExist();
    }

    @Test
    void should_not_throw_when_write_fails() throws Exception {
        Path directory = Files.createDirectory(tempDir.resolve("as-directory"));
        DiagnosisAuditRecorder recorder = new DiagnosisAuditRecorder(objectMapper, true, directory.toString());

        assertThatCode(() -> recorder.record(record("trace-1", "PO-109"))).doesNotThrowAnyException();
    }

    private static DiagnosisAuditRecord record(String traceId, String orderNo) {
        return new DiagnosisAuditRecord(
                "2026-12-26T10:00:00Z", traceId, orderNo, "到货了吗",
                "rule", "RuleBasedDiagnosisPlanner", "http", null, null,
                "NO_ANOMALY", "AUTO", "货物已到仓并完成入库，未发现异常", "无需处置", true,
                List.of(new EvidenceItem("planner", true, "DELIVERY_DIAGNOSIS tools=[]")),
                List.of("queryLogistics"),
                List.of(new NodeMetric("collect", 5, 12, 4), new NodeMetric("output", 4, 8, 0)),
                9, 20);
    }
}
