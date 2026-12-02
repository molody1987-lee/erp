package com.example.erp.interfaces.gateway;

import com.example.erp.domain.gateway.model.GatewayTool;
import com.example.erp.interfaces.common.ApiResponse;
import com.example.erp.interfaces.gateway.response.GatewayInfoResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

/**
 * 网关元信息（便于调试，不参与 MCP 协议）。
 */
@RestController
@RequestMapping("/api/gateway")
public class GatewayInfoController {

    @GetMapping("/info")
    public ApiResponse<GatewayInfoResponse> info() {
        List<String> tools = Arrays.stream(GatewayTool.values())
                .map(GatewayTool::toolName)
                .toList();
        return ApiResponse.success(new GatewayInfoResponse("erp-mcp-gateway", tools));
    }
}
