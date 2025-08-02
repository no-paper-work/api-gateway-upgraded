/**
 * @package com.nopaper.work.gateway.filter -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 3:10:07 am
 * @git 
 */
package com.nopaper.work.gateway.filter;


import com.nopaper.work.gateway.utility.CryptoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
 * A conditional global filter that performs end-to-end encryption and decryption.
 * It activates only if the request contains the 'X-Content-Encrypted: true' header.
 * If active, it decrypts the request body and encrypts the response body.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class CryptoFilter implements GlobalFilter, Ordered {

    private final CryptoService cryptoService;
    private static final String ENCRYPTION_HEADER = "X-Content-Encrypted";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        boolean isEncryptionRequired = "true".equalsIgnoreCase(exchange.getRequest().getHeaders().getFirst(ENCRYPTION_HEADER));

        if (!isEncryptionRequired) {
            log.debug("Skipping crypto filter as header is not present.");
            return chain.filter(exchange);
        }

        log.info("Applying crypto filter as per header.");

        // Request Decryption
        ServerHttpRequest decoratedRequest = new ServerHttpRequestDecorator(exchange.getRequest()) {
            @Override
            public Flux<DataBuffer> getBody() {
                return DataBufferUtils.join(super.getBody())
                    .flatMap(dataBuffer -> {
                        byte[] bodyBytes = new byte[dataBuffer.readableByteCount()];
                        dataBuffer.read(bodyBytes);
                        DataBufferUtils.release(dataBuffer);
                        String encryptedBody = new String(bodyBytes, StandardCharsets.UTF_8);
                        
                        return cryptoService.decrypt(encryptedBody)
                            .map(decryptedBody -> {
                                byte[] decryptedBytes = decryptedBody.getBytes(StandardCharsets.UTF_8);
                                getHeaders().setContentLength(decryptedBytes.length);
                                return exchange.getResponse().bufferFactory().wrap(decryptedBytes);
                            });
                    }).flux();
            }
        };

        // Response Encryption
        ServerHttpResponse decoratedResponse = new ServerHttpResponseDecorator(exchange.getResponse()) {
            @Override
            public Mono<Void> writeWith(org.reactivestreams.Publisher<? extends DataBuffer> body) {
                return DataBufferUtils.join(Flux.from(body))
                    .flatMap(dataBuffer -> {
                        byte[] bodyBytes = new byte[dataBuffer.readableByteCount()];
                        dataBuffer.read(bodyBytes);
                        DataBufferUtils.release(dataBuffer);
                        String plainTextBody = new String(bodyBytes, StandardCharsets.UTF_8);
                        
                        return cryptoService.encrypt(plainTextBody)
                            .flatMap(encryptedBody -> {
                                byte[] encryptedBytes = encryptedBody.getBytes(StandardCharsets.UTF_8);
                                getHeaders().setContentLength(encryptedBytes.length);
                                DataBuffer buffer = getDelegate().bufferFactory().wrap(encryptedBytes);
                                return getDelegate().writeWith(Mono.just(buffer));
                            });
                    });
            }
        };

        return chain.filter(exchange.mutate().request(decoratedRequest).response(decoratedResponse).build());
    }

    @Override
    public int getOrder() {
        // Runs before templating but after authentication.
        return 10;
    }
}