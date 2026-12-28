package com.item.platform.multiagent.request;

import com.item.platform.multiagent.exception.InvalidAgentRequestException;

/**
 * Agent 接口请求体。
 *
 * @param message 用户输入消息
 */
public record AgentRequestRecord(String message) {

    /**
     * 校验并返回清洗后的消息内容。
     *
     * @return 去除首尾空白后的消息
     */
    public String checkedMessage() {
        if (message == null || message.isBlank() || message.length() > 2000) {
            throw new InvalidAgentRequestException("请提交 1 至 2000 个字符的消息");
        }
        return message.strip();
    }
}
