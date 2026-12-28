package com.item.platform.multiagent.response;

import java.util.List;

/**
 * Agent 执行响应。
 *
 * @param mode   执行模式，区分 live 与 demo
 * @param agents 参与处理的智能体名称列表
 * @param answer 最终回复内容
 */
public record AgentResponseRecord(String mode, List<String> agents, String answer) {

    /**
     * 根据运行环境构建响应对象。
     *
     * @param live   是否为真实模型调用
     * @param agents 参与处理的智能体
     * @param answer 最终回复内容
     */
    public AgentResponseRecord(boolean live, List<String> agents, String answer) {
        this(live ? "live" : "demo", List.copyOf(agents), answer);
    }
}
