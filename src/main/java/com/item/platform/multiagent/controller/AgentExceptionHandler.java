package com.item.platform.multiagent.controller;

import com.item.platform.multiagent.exception.AgentExecutionException;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * 统一处理 Agent 相关接口异常。
 */
@RestControllerAdvice
public class AgentExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(AgentExceptionHandler.class);
    private static final String EXECUTION_FAILED_MESSAGE = "Agent 执行失败，请检查运行环境、模型和凭据";
    private static final String EXECUTION_TIMEOUT_MESSAGE = "Agent 执行超时";

    /**
     * 处理参数校验类异常。
     */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> invalid(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", e.getReason()));
    }

    /**
     * 处理执行阶段异常，并按错误类型返回统一响应。
     */
    @ExceptionHandler(AgentExecutionException.class)
    ResponseEntity<Map<String, String>> failure(Exception e) {
        log.warn("Agent execution failed ({})", e.getClass().getSimpleName());
        Exception rootCause = findRootCause(e);
        if (isTimeout(rootCause)) {
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                    .body(Map.of("error", EXECUTION_TIMEOUT_MESSAGE));
        }
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("error", EXECUTION_FAILED_MESSAGE));
    }

    private Exception findRootCause(Exception exception) {
        Exception cause = exception;
        while (cause.getCause() instanceof Exception nested) {
            cause = nested;
        }
        return cause;
    }

    private boolean isTimeout(Exception exception) {
        return exception instanceof TimeoutException
                || exception instanceof java.io.InterruptedIOException;
    }
}
