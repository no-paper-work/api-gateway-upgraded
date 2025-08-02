/**
 * @package com.nopaper.work.gateway.configurations -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 3:00:35 am
 * @git 
 */
package com.nopaper.work.gateway.filter;


import java.util.Objects;
import java.util.UUID;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.nopaper.work.gateway.services.LoggingService;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * A global filter responsible for observability concerns:
 * 1.  Adds a unique 'requestId' for easier log tracking.
 * 2.  Logs incoming request details.
 * 3.  Tracks the total processing time (latency).
 * 4.  Logs outgoing response details.
 * 5.  Asynchronously saves the request log to a persistent database via LoggingService.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class ObservabilityFilter implements GlobalFilter, Ordered {

    private final LoggingService loggingService;
    private final Tracer tracer; // Injected by OpenTelemetry starter

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startTime = System.currentTimeMillis();
        String requestId = UUID.randomUUID().toString();
        String clientIp = Objects.requireNonNull(exchange.getRequest().getRemoteAddress()).getAddress().getHostAddress();

        // Add attributes to the exchange for use in other filters
        exchange.getAttributes().put("requestId", requestId);
        exchange.getAttributes().put("startTime", startTime);

        // Get the current traceId from OpenTelemetry and add it to the exchange
        String traceId = "123"; // Span.current().getSpanContext().getTraceId();
        exchange.getAttributes().put("traceId", traceId);

        log.info("Request In -> RequestId: [{}], TraceId: [{}], Method: {}, URI: {}, Client IP: {}",
                requestId, traceId, exchange.getRequest().getMethod(), exchange.getRequest().getURI(), clientIp);

        // Continue the filter chain. The `then()` block executes after the response is ready.
        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            long duration = System.currentTimeMillis() - startTime;
            log.info("Request Out -> RequestId: [{}], TraceId: [{}], Status: {}, Duration: {}ms",
                    requestId, traceId, exchange.getResponse().getStatusCode(), duration);

            // Asynchronously log the request to the database without blocking the response.
            loggingService.logRequest(exchange, duration).subscribe();
        }));
    }

    @Override
    public int getOrder() {
        // Runs immediately after the IP blacklist filter.
        return -90;
    }
}