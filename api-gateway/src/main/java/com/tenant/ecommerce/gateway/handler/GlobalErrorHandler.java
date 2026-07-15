package com.tenant.ecommerce.gateway.handler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.cloud.gateway.support.TimeoutException;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Global error handler for the API Gateway.
 * Catches all unhandled exceptions and returns structured JSON error responses
 * matching the Result<T> format from the common module.
 * <p>
 * Uses WebFlux-compatible error handling (no servlet API).
 */
@Slf4j
@Order(-1)
@Component
public class GlobalErrorHandler implements ErrorWebExceptionHandler {

    private final ObjectMapper objectMapper;

    public GlobalErrorHandler() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        log.error("Gateway error: {}", ex.getMessage(), ex);

        ServerHttpResponse response = exchange.getResponse();
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        HttpStatus httpStatus;
        int code;
        String message;

        if (ex instanceof ResponseStatusException statusException) {
            httpStatus = HttpStatus.resolve(statusException.getStatusCode().value());
            if (httpStatus == null) {
                httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
            }
            code = statusException.getStatusCode().value();
            message = statusException.getReason() != null ? statusException.getReason() : httpStatus.getReasonPhrase();
        } else if (ex instanceof TimeoutException || ex instanceof java.util.concurrent.TimeoutException) {
            httpStatus = HttpStatus.SERVICE_UNAVAILABLE;
            code = 503;
            message = "Service timed out. Please try again later.";
        } else if (ex instanceof NotFoundException) {
            httpStatus = HttpStatus.NOT_FOUND;
            code = 404;
            message = "Service not found";
        } else if (ex instanceof IllegalStateException
                && ex.getMessage() != null
                && ex.getMessage().contains("RateLimiter")) {
            httpStatus = HttpStatus.TOO_MANY_REQUESTS;
            code = 429;
            message = "Too many requests. Please try again later.";
        } else {
            httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
            code = 500;
            message = "Internal server error";
        }

        response.setStatusCode(httpStatus);

        Map<String, Object> errorBody = new HashMap<>();
        errorBody.put("code", code);
        errorBody.put("message", message);
        errorBody.put("timestamp", Instant.now().toEpochMilli());

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(errorBody);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize error response", e);
            bytes = ("{\"code\":" + code + ",\"message\":\"" + message + "\"," +
                    "\"timestamp\":" + Instant.now().toEpochMilli() + "}").getBytes();
        }

        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
