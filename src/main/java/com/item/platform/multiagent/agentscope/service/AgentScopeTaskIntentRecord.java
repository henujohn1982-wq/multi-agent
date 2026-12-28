package com.item.platform.multiagent.agentscope.service;

import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskAction;
import java.util.List;
import java.util.Optional;

/**
 * 用户任务意图。
 *
 * @param scenarioType      场景类型
 * @param orderId           订单号
 * @param warehouseName     仓库名称
 * @param productName       商品名称
 * @param stockThreshold   补货阈值
 * @param shippingAddress 收货地址
 * @param actions         需要执行的动作列表
 */
public record AgentScopeTaskIntentRecord(
        AgentScopeScenarioType scenarioType,
        String orderId,
        String warehouseName,
        String productName,
        Integer stockThreshold,
        String shippingAddress,
        List<AgentScopeTaskAction> actions) {

    public AgentScopeTaskIntentRecord {
        actions = actions == null ? List.of() : List.copyOf(actions);
    }

    /**
     * 返回订单号。
     */
    public Optional<String> orderIdOptional() {
        return Optional.ofNullable(orderId);
    }

    /**
     * 返回仓库名称。
     */
    public Optional<String> warehouseNameOptional() {
        return Optional.ofNullable(warehouseName);
    }

    /**
     * 返回商品名称。
     */
    public Optional<String> productNameOptional() {
        return Optional.ofNullable(productName);
    }

    /**
     * 返回库存阈值。
     */
    public Optional<Integer> stockThresholdOptional() {
        return Optional.ofNullable(stockThreshold);
    }

    /**
     * 返回收货地址。
     */
    public Optional<String> shippingAddressOptional() {
        return Optional.ofNullable(shippingAddress);
    }

    /**
     * 判断是否包含指定动作。
     */
    public boolean hasAction(AgentScopeTaskAction action) {
        return actions.contains(action);
    }
}
