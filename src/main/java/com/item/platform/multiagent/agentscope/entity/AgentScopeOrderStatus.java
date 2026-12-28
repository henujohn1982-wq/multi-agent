package com.item.platform.multiagent.agentscope.entity;

/**
 * 订单状态。
 */
public enum AgentScopeOrderStatus {
    PENDING_SHIPMENT("待发货"),
    SHIPPED("已发货"),
    CANCELLED("已取消");

    private final String description;

    AgentScopeOrderStatus(String description) {
        this.description = description;
    }

    /**
     * 返回中文状态描述。
     */
    public String description() {
        return description;
    }
}
