package com.item.platform.multiagent.agentscope.dto;

import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskAction;
import java.util.List;
import java.util.Optional;

/**
 * 结构化任务计划。
 *
 * @param scenarioType    场景类型
 * @param goal            用户目标
 * @param orderId         订单号
 * @param warehouseName   仓库名称
 * @param productName     商品名称
 * @param stockThreshold  补货阈值
 * @param shippingAddress 收货地址
 * @param steps           执行步骤
 */
public record AgentScopeTaskPlanDTO(
        AgentScopeScenarioType scenarioType,
        String goal,
        String orderId,
        String warehouseName,
        String productName,
        Integer stockThreshold,
        String shippingAddress,
        List<AgentScopeTaskStepDTO> steps) {

    public AgentScopeTaskPlanDTO {
        steps = steps == null ? List.of() : List.copyOf(steps);
    }

    public Optional<String> orderIdOptional() {
        return Optional.ofNullable(orderId);
    }

    public Optional<String> warehouseNameOptional() {
        return Optional.ofNullable(warehouseName);
    }

    public Optional<String> productNameOptional() {
        return Optional.ofNullable(productName);
    }

    public Optional<Integer> stockThresholdOptional() {
        return Optional.ofNullable(stockThreshold);
    }

    public Optional<String> shippingAddressOptional() {
        return Optional.ofNullable(shippingAddress);
    }

    public boolean hasAction(AgentScopeTaskAction action) {
        return steps.stream().anyMatch(step -> step.action() == action);
    }
}
