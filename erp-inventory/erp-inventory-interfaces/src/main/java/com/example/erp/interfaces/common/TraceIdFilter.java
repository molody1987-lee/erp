package com.example.erp.interfaces.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * traceId 入站过滤器：读取请求头 X-Trace-Id，合法则复用，否则生成 32 位十六进制；
 * 写入 MDC（key = traceId）供日志输出，并回写响应头便于前端/调用方排查。
 * 必须最先执行，保证后续所有 Filter、业务日志都带 traceId。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    /** MDC 中的 traceId 键名，需与日志 pattern 中的 %X{traceId} 保持一致 */
    public static final String TRACE_ID = "traceId";
    /** 跨服务透传的请求头/响应头名称 */
    public static final String HEADER = "X-Trace-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        // 上游 traceId 合法则沿用，保证一次调用链只有一个 traceId
        String traceId = isValid(incoming) ? incoming : UUID.randomUUID().toString().replace("-", "");
        MDC.put(TRACE_ID, traceId);
        response.setHeader(HEADER, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            // 线程池复用，必须清理，避免 traceId 串到下一个请求
            MDC.remove(TRACE_ID);
        }
    }

    /**
     * 合法性校验：防止外部传入超长或含特殊字符的值污染日志。
     */
    private boolean isValid(String value) {
        return value != null && !value.isBlank() && value.length() <= 64
                && value.chars().allMatch(c -> Character.isLetterOrDigit(c) || c == '-' || c == '_');
    }
}
