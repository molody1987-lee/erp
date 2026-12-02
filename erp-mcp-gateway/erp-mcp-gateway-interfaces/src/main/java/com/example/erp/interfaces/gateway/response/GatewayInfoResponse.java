package com.example.erp.interfaces.gateway.response;

import java.util.List;

/**
 * 网关信息响应。
 */
public record GatewayInfoResponse(String name, List<String> tools) {
}
