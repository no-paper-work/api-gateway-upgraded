/**
 * @package com.nopaper.work.gateway.exceptions -> gateway
 * @author saikatbarman
 * @date 2025 02-Aug-2025 3:15:23 am
 * @git 
 */
package com.nopaper.work.gateway.exceptions;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nopaper.work.gateway.records.ErrorResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * A global error handler that catches all unhandled exceptions within the gateway.
 * It formats the error into a standardized JSON response, ensuring clients
 * receive a consistent error structure regardless of where the error occurred.
 */
@Component
@Order(-1) // Gives it higher priority than default error handlers.
@Slf4j
@RequiredArgsConstructor
public class GlobalErrorHandler implements ErrorWebExceptionHandler {

    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        // Log the full exception for internal debugging.
        log.error("An unhandled exception occurred: {}", ex.getMessage(), ex);

        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        String errorCode = "GW-5000";
        String message = "An unexpected internal server error occurred.";

        // Map specific, known exceptions to more informative error responses.
        if (ex instanceof ResponseStatusException rse) {
            status = (HttpStatus) rse.getStatusCode();
            errorCode = "GW-" + status.value();
            message = rse.getReason() != null ? rse.getReason() : status.getReasonPhrase();
        } else if (ex instanceof SecurityException) {
            status = HttpStatus.UNAUTHORIZED;
            errorCode = "GW-4001";
            message = "Authentication failure.";
        }
        // Add more 'else if' blocks here for other custom exceptions.

        ErrorResponse errorResponse = new ErrorResponse(
            LocalDateTime.now(),
            exchange.getRequest().getPath().value(),
            status.value(),
            errorCode,
            message
        );

        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBufferFactory bufferFactory = exchange.getResponse().bufferFactory();

        try {
            // Serialize the error response to JSON and write it to the response body.
            byte[] errorBytes = objectMapper.writeValueAsBytes(errorResponse);
            return exchange.getResponse().writeWith(Mono.just(bufferFactory.wrap(errorBytes)));
        } catch (JsonProcessingException e) {
            log.error("Critical error: Failed to serialize the error response object.", e);
            // Fallback if serialization fails.
            return exchange.getResponse().setComplete();
        }
    }
}