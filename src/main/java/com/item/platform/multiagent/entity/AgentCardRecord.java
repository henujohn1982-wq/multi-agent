package com.item.platform.multiagent.entity;

import com.item.platform.multiagent.exception.AgentExecutionException;
import java.util.List;

/**
 * 客服智能体定义。
 * <p>
 * 该记录类型保持不可变，只允许调用显式注册的转接目标。
 */
public record AgentCardRecord(
        String name,
        String description,
        String instructions,
        List<AgentCardRecord> handoffs
) {

    /**
     * 创建智能体定义，并复制转接列表，避免外部修改内部状态。
     */
    public AgentCardRecord {
        handoffs = List.copyOf(handoffs);
    }

    /**
     * 返回当前智能体在工具调用中的转接名称。
     *
     * @return 转接工具名
     */
    public String toolName() {
        return "transfer_to_" + name;
    }

    /**
     * 根据工具名解析转接目标。
     *
     * @param toolName 工具调用名
     * @return 对应的目标智能体
     */
    public AgentCardRecord resolve(String toolName) {
        return handoffs.stream()
                .filter(target -> target.toolName().equals(toolName))
                .findFirst()
                .orElseThrow(() -> new AgentExecutionException("Unregistered handoff"));
    }
}
