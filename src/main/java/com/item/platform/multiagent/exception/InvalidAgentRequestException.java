package com.item.platform.multiagent.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * 表示接口请求参数不合法。
 */
public class InvalidAgentRequestException extends ResponseStatusException {

    /**
     * 使用错误消息构造异常。
     *
     * @param reason 错误原因
     */
    public InvalidAgentRequestException(String reason) {
        super(HttpStatus.BAD_REQUEST, reason);
    }
}
