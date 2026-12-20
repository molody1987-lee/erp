package com.example.erp.infrastructure.agent.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * traceId 出站拦截器：Feign 调用前从 MDC 取出当前 traceId，透传给下游服务。
 * <p>
 * 注意：infrastructure 层不允许依赖 interfaces 层（入站过滤器在该层），
 * 因此这里的常量是与入站过滤器约定好的同值副本，修改时必须同步。
 */
@Slf4j
@Component
public class TraceIdFeignInterceptor implements RequestInterceptor {

    /** 与入站过滤器的 MDC 键名保持一致 */
    private static final String TRACE_ID = "traceId";
    /** 与入站过滤器的请求头名称保持一致 */
    private static final String HEADER = "X-Trace-Id";

    @Override
    public void apply(RequestTemplate template) {
        String traceId = MDC.get(TRACE_ID);
        log.debug("feign 透传 traceId={} url={}", traceId, template.url());
        if (traceId != null && !traceId.isBlank()) {
            template.header(HEADER, traceId);
        }
    }
}
