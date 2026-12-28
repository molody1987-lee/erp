package com.example.erp.domain.agent.diagnosis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

/**
 * 决策矩阵测试：穷举全部 400 种证据快照。
 *
 * <p>快照 = 四个事实维度的取值组合，其中「该维度未被查询」记为 null。
 * 每个维度多一个「未查询」状态，因此总数为
 * (3+1) × (4+1) × (4+1) × (3+1) = 400，按查询维度数分层为 1 / 14 / 73 / 168 / 144。
 *
 * <p>{@code diagnosis/decision-matrix.csv} 是规格载体，与实现一一对应：
 * 修改规则时必须同步更新该文件，否则本测试失败即视为规格漂移。
 */
class DiagnosisDecisionMatrixTest {

    private static final String MATRIX_RESOURCE = "/diagnosis/decision-matrix.csv";

    /** 矩阵总格数：四个维度各含一个「未查询」状态。 */
    private static final int EXPECTED_CELL_COUNT = 400;

    @ParameterizedTest(name = "{0}")
    @MethodSource("matrixRows")
    void should_match_decision_matrix_when_facts_given(MatrixRow row) {
        DeliveryFacts facts = row.facts();

        boolean contradiction = DiagnosisRules.hasContradiction(facts);
        boolean evidenceGap = DiagnosisRules.isEvidenceInsufficient(facts);
        RootCause rootCause = decideRootCause(facts, contradiction, evidenceGap);

        assertThat(contradiction).as("矛盾标记 %s", row).isEqualTo(row.contradiction());
        assertThat(evidenceGap).as("证据缺口 %s", row).isEqualTo(row.evidenceGap());
        assertThat(rootCause).as("根因 %s", row).isEqualTo(row.rootCause());
        assertThat(DiagnosisRules.control(evidenceGap, contradiction, rootCause))
                .as("控制等级 %s", row).isEqualTo(row.control());
    }

    @Test
    void should_cover_all_400_fact_combinations_when_matrix_loaded() {
        List<MatrixRow> rows = matrixRows();

        assertThat(rows).hasSize(EXPECTED_CELL_COUNT);
        assertThat(rows).extracting(MatrixRow::caseId).doesNotHaveDuplicates();
        // 同一快照不允许出现两行，防止漏格或重复格
        assertThat(rows).extracting(row -> factsKey(row.facts())).doesNotHaveDuplicates();

        Map<Integer, Long> cellsByQueryDimCount = rows.stream()
                .collect(Collectors.groupingBy(
                        MatrixRow::queryDimCount, TreeMap::new, Collectors.counting()));
        assertThat(cellsByQueryDimCount)
                .as("按查询维度数分层：0 维 1 格、1 维 14 格、2 维 73 格、3 维 168 格、4 维 144 格")
                .containsExactly(
                        entry(0, 1L),
                        entry(1, 14L),
                        entry(2, 73L),
                        entry(3, 168L),
                        entry(4, 144L));
    }

    @Test
    void should_hold_safety_invariants_when_control_decided() {
        for (MatrixRow row : matrixRows()) {
            DeliveryFacts facts = row.facts();
            boolean contradiction = DiagnosisRules.hasContradiction(facts);
            boolean evidenceGap = DiagnosisRules.isEvidenceInsufficient(facts);
            RootCause rootCause = decideRootCause(facts, contradiction, evidenceGap);
            ControlSuggestion control = DiagnosisRules.control(evidenceGap, contradiction, rootCause);

            switch (control) {
                case BLOCK -> assertThat(evidenceGap || contradiction)
                        .as("BLOCK 必须由证据缺口或数据矛盾触发 %s", row).isTrue();
                case HUMAN -> {
                    assertThat(evidenceGap).as("HUMAN 不得同时是证据缺口 %s", row).isFalse();
                    assertThat(contradiction).as("HUMAN 不得同时是数据矛盾 %s", row).isFalse();
                    assertThat(rootCause).as("HUMAN 只允许出现在无法定位时 %s", row)
                            .isEqualTo(RootCause.UNDETERMINED);
                }
                case AUTO -> {
                    assertThat(evidenceGap).as("AUTO 不得带证据缺口 %s", row).isFalse();
                    assertThat(contradiction).as("AUTO 不得带数据矛盾 %s", row).isFalse();
                    assertThat(rootCause)
                            .as("AUTO 不允许输出无法定位类根因 %s", row)
                            .isNotIn(RootCause.UNDETERMINED, RootCause.EVIDENCE_GAP,
                                    RootCause.DATA_CONTRADICTION);
                }
            }
        }
    }

    /**
     * 与流程图中 gate 节点的口径保持一致：缺口优先于矛盾，矛盾优先于普通根因。
     */
    private static RootCause decideRootCause(DeliveryFacts facts, boolean contradiction, boolean evidenceGap) {
        if (evidenceGap) {
            return RootCause.EVIDENCE_GAP;
        }
        return contradiction ? RootCause.DATA_CONTRADICTION : DiagnosisRules.judge(facts);
    }

    private static String factsKey(DeliveryFacts facts) {
        return facts.orderStatus() + "|" + facts.logisticsStatus() + "|"
                + facts.warehouseStatus() + "|" + facts.supplierStatus();
    }

    static List<MatrixRow> matrixRows() {
        List<MatrixRow> rows = new ArrayList<>();
        try (InputStream stream = DiagnosisDecisionMatrixTest.class.getResourceAsStream(MATRIX_RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException("决策矩阵文件缺失：" + MATRIX_RESOURCE);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line = reader.readLine();
                if (line == null) {
                    throw new IllegalStateException("决策矩阵文件为空：" + MATRIX_RESOURCE);
                }
                int lineNo = 1;
                while ((line = reader.readLine()) != null) {
                    lineNo++;
                    if (line.isBlank()) {
                        continue;
                    }
                    rows.add(parseRow(line, lineNo));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("读取决策矩阵失败：" + MATRIX_RESOURCE, e);
        }
        return rows;
    }

    private static MatrixRow parseRow(String line, int lineNo) {
        String[] cells = line.split(",", -1);
        if (cells.length != 10) {
            throw new IllegalStateException("决策矩阵第 " + lineNo + " 行列数应为 10，实际 " + cells.length);
        }
        DeliveryFacts facts = new DeliveryFacts(
                enumOrNull(OrderStatus.class, cells[2]),
                enumOrNull(LogisticsStatus.class, cells[3]),
                enumOrNull(WarehouseStatus.class, cells[4]),
                enumOrNull(SupplierStatus.class, cells[5]));
        return new MatrixRow(
                cells[0],
                Integer.parseInt(cells[1]),
                facts,
                Boolean.parseBoolean(cells[6]),
                Boolean.parseBoolean(cells[7]),
                RootCause.valueOf(cells[8]),
                ControlSuggestion.valueOf(cells[9]));
    }

    private static <E extends Enum<E>> E enumOrNull(Class<E> type, String value) {
        return value.isBlank() ? null : Enum.valueOf(type, value);
    }

    /**
     * 一格的完整期望值：事实快照 + 两个判定中间量 + 最终结论。
     */
    record MatrixRow(
            String caseId,
            int queryDimCount,
            DeliveryFacts facts,
            boolean contradiction,
            boolean evidenceGap,
            RootCause rootCause,
            ControlSuggestion control) {

        @Override
        public String toString() {
            return "%s[query=%d, order=%s, logistics=%s, warehouse=%s, supplier=%s]".formatted(
                    caseId, queryDimCount,
                    facts.orderStatus(), facts.logisticsStatus(),
                    facts.warehouseStatus(), facts.supplierStatus());
        }
    }
}
