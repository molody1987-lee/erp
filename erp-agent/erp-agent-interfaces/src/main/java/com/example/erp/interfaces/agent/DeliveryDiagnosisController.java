package com.example.erp.interfaces.agent;

import com.example.erp.application.agent.query.DiagnoseDeliveryQuery;
import com.example.erp.application.agent.query.DiagnoseDeliveryQueryHandler;
import com.example.erp.application.agent.query.DiagnoseDeliveryResult;
import com.example.erp.interfaces.agent.request.DiagnoseDeliveryRequest;
import com.example.erp.interfaces.agent.response.DiagnoseDeliveryResponse;
import com.example.erp.interfaces.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 到货异常诊断入口：只做协议转换与调用 QueryHandler。
 */
@RestController
@RequestMapping("/delivery-diagnoses")
@RequiredArgsConstructor
public class DeliveryDiagnosisController {

    private final DiagnoseDeliveryQueryHandler queryHandler;

    @PostMapping
    public ApiResponse<DiagnoseDeliveryResponse> diagnose(@Valid @RequestBody DiagnoseDeliveryRequest request) {
        DiagnoseDeliveryResult result = queryHandler.handle(
                new DiagnoseDeliveryQuery(request.orderNo(), request.operatorId(), request.question()));

        return ApiResponse.success(toResponse(result));
    }

    private static DiagnoseDeliveryResponse toResponse(DiagnoseDeliveryResult result) {
        List<DiagnoseDeliveryResponse.EvidenceItem> evidence = result.evidence().stream()
                .map(item -> new DiagnoseDeliveryResponse.EvidenceItem(
                        item.tool(), item.success(), item.summary()))
                .toList();

        List<DiagnoseDeliveryResponse.NodeMetric> metrics = result.nodeMetrics().stream()
                .map(metric -> new DiagnoseDeliveryResponse.NodeMetric(
                        metric.node(), metric.durationMs(), metric.tokensEstimated(), metric.toolCalls()))
                .toList();

        return new DiagnoseDeliveryResponse(
                result.orderNo(),
                result.rootCause(),
                result.conclusion(),
                result.controlSuggestion(),
                result.suggestedAction(),
                result.requiresConfirmation(),
                evidence,
                result.reliedOn(),
                metrics,
                new DiagnoseDeliveryResponse.RuntimeMeta(
                        result.runtimeInfo().planner(),
                        result.runtimeInfo().plannerBean(),
                        result.runtimeInfo().dataSource(),
                        result.runtimeInfo().model(),
                        result.runtimeInfo().promptVersion()));
    }
}
