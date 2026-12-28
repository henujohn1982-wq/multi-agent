package com.item.platform.multiagent.agent;

import com.item.platform.multiagent.entity.AgentCardRecord;
import com.item.platform.multiagent.exception.AgentExecutionException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 智能体注册工厂，负责保存 AgentCardRecord 并按名称发现定义。
 */
public class AgentFactory {
    private final Map<String, AgentCardRecord> registry = new LinkedHashMap<>();

    /**
     * 注册智能体定义。
     *
     * @param agentCardRecord 智能体定义
     * @return 当前工厂实例
     */
    public AgentFactory register(AgentCardRecord agentCardRecord) {
        registry.put(agentCardRecord.name(), agentCardRecord);
        return this;
    }

    /**
     * 根据名称发现智能体定义。
     *
     * @param name 智能体名称
     * @return 不可变的智能体定义
     */
    public AgentCardRecord discover(String name) {
        AgentCardRecord agentCardRecord = registry.get(name);
        if (agentCardRecord == null) {
            throw new AgentExecutionException("Agent card not registered: " + name);
        }
        return agentCardRecord;
    }
}
