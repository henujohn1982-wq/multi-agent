package com.item.platform.multiagent.exception;

/**
 * 表示 Agent 工作流执行失败。
 */
public class AgentExecutionException extends RuntimeException {

    /**
     * 使用错误消息构造异常。
     *
     * @param message 错误消息
     */
    public AgentExecutionException(String message) {
        super(message);
    }

    /**
     * 使用错误消息和根因构造异常。
     *
     * @param message 错误消息
     * @param cause   根因异常
     */
    public AgentExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
