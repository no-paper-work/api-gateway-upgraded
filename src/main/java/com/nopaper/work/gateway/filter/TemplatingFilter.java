/**
 * @package com.nopaper.work.gateway.configurations -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 3:00:35 am
 * @git 
 */

package com.nopaper.work.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nopaper.work.gateway.records.RequestMetadata;
import com.nopaper.work.gateway.records.StandardizedRequest;
import com.nopaper.work.gateway.records.StandardizedResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.nio.charset.StandardCharsets;

/**
 * A global filter that enforces a standard request/response template.
 * It wraps the original request payload with metadata before sending it to downstream services.
 * It also wraps the response from the service into a standard response format before it is encrypted and sent to the client.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class TemplatingFilter implements GlobalFilter, Ordered {

    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // This filter should only apply if encryption is active, to avoid wrapping plain JSON.
        if (!"true".equalsIgnoreCase(exchange.getRequest().getHeaders().getFirst("X-Content-Encrypted"))) {
            return chain.filter(exchange);
        }
        
        log.info("Applying request/response templating.");

        // Request Transformation
        ServerHttpRequest decoratedRequest = new ServerHttpRequestDecorator(exchange.getRequest()) {
            @Override
            public Flux<DataBuffer> getBody() {
                return DataBufferUtils.join(super.getBody())
                    .flatMap(dataBuffer -> {
                        // This body is the DECRYPTED payload from CryptoFilter
                        byte[] bodyBytes = new byte[dataBuffer.readableByteCount()];
                        dataBuffer.read(bodyBytes);
                        DataBufferUtils.release(dataBuffer);
                        String payload = new String(bodyBytes, StandardCharsets.UTF_8);

                        String authority = exchange.getRequest().getHeaders().getFirst("X-User-Roles");
                        String requestId = (String) exchange.getAttributes().get("requestId");

                        RequestMetadata metadata = new RequestMetadata(requestId, authority, System.currentTimeMillis());
                        StandardizedRequest<?> request = new StandardizedRequest<>(metadata, payload);
                        
                        try {
                            byte[] newBody = objectMapper.writeValueAsBytes(request);
                            getHeaders().setContentLength(newBody.length);
                            return Mono.just(exchange.getResponse().bufferFactory().wrap(newBody));
                        } catch (Exception e) {
                            return Mono.error(new RuntimeException("Failed to serialize standardized request", e));
                        }
                    }).flux();
            }
        };

        // Response Transformation
        ServerHttpResponse decoratedResponse = new ServerHttpResponseDecorator(exchange.getResponse()) {
            @Override
            public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
                return DataBufferUtils.join(Flux.from(body))
                    .flatMap(dataBuffer -> {
                        // This body is the PLAIN TEXT response from the downstream service
                        byte[] bodyBytes = new byte[dataBuffer.readableByteCount()];
                        dataBuffer.read(bodyBytes);
                        DataBufferUtils.release(dataBuffer);
                        String serviceResponse = new String(bodyBytes, StandardCharsets.UTF_8);

                        StandardizedResponse<?> response = new StandardizedResponse<>("SUCCESS", serviceResponse, null);
                        
                        try {
                            byte[] newBody = objectMapper.writeValueAsBytes(response);
                            getHeaders().setContentLength(newBody.length);
                            return getDelegate().writeWith(Mono.just(getDelegate().bufferFactory().wrap(newBody)));
                        } catch (Exception e) {
                            log.error("Failed to serialize standardized response", e);
                            byte[] errorBody = "{\"status\":\"ERROR\",\"data\":null,\"error\":{\"code\":\"500\",\"message\":\"Gateway Error\"}}".getBytes();
                            getHeaders().setContentLength(errorBody.length);
                            return getDelegate().writeWith(Mono.just(getDelegate().bufferFactory().wrap(errorBody)));
                        }
                    });
            }
        };

        return chain.filter(exchange.mutate().request(decoratedRequest).response(decoratedResponse).build());
    }

    @Override
    public int getOrder() {
        // Must run AFTER crypto decryption and BEFORE crypto encryption.
        return 20;
    }
}