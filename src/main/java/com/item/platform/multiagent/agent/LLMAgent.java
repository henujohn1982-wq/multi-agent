package com.item.platform.multiagent.agent;

import com.item.platform.multiagent.entity.AgentCardRecord;
import com.openai.models.responses.ResponseInputItem;
import com.openai.models.responses.ResponseOutputItem;
import java.util.List;

/**
 * 模型调用抽象，便于在真实模型和演示模型之间切换。
 */
@FunctionalInterface
public interface LLMAgent {
    /**
     * 调用指定智能体，并返回模型输出。
     *
     * @param agent 当前处理消息的智能体
     * @param input 当前轮次输入
     * @return 模型输出项
     */
    List<ResponseOutputItem> invoke(AgentCardRecord agent, List<ResponseInputItem> input);
}
