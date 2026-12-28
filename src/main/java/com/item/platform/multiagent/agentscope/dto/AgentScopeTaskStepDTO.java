package com.item.platform.multiagent.agentscope.dto;

import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskAction;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskExecutionMode;
import java.util.List;

/**
 * 任务计划步骤。
 *
 * @param stepId         步骤标识
 * @param action         动作类型
 * @param dependsOn      依赖步骤
 * @param executionMode  执行方式
 * @param reasoning      规划原因
 */
public record AgentScopeTaskStepDTO(
        String stepId,
        AgentScopeTaskAction action,
        List<String> dependsOn,
        AgentScopeTaskExecutionMode executionMode,
        String reasoning) {

    public AgentScopeTaskStepDTO {
        dependsOn = dependsOn == null ? List.of() : List.copyOf(dependsOn);
        executionMode = executionMode == null ? AgentScopeTaskExecutionMode.SERIAL : executionMode;
    }
}
