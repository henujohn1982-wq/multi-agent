package com.item.platform.multiagent.agentscope.entity;

import java.math.BigDecimal;

/**
 * 订单实体。
 *
 * @param orderId          订单号
 * @param productName      商品名称
 * @param amount           订单金额
 * @param shippingAddress  收货地址
 * @param orderStatus      订单状态
 * @param refundRequested  是否已申请退款
 */
public record AgentScopeOrderEntity(
        String orderId,
        String productName,
        BigDecimal amount,
        String shippingAddress,
        AgentScopeOrderStatus orderStatus,
        boolean refundRequested) {

    /**
     * 返回取消后的订单副本。
     */
    public AgentScopeOrderEntity cancel() {
        return new AgentScopeOrderEntity(orderId, productName, amount,
                shippingAddress, AgentScopeOrderStatus.CANCELLED, refundRequested);
    }

    /**
     * 返回已申请退款的订单副本。
     */
    public AgentScopeOrderEntity requestRefund() {
        return new AgentScopeOrderEntity(orderId, productName, amount,
                shippingAddress, orderStatus, true);
    }

    /**
     * 返回修改收货地址后的订单副本。
     */
    public AgentScopeOrderEntity updateShippingAddress(String newShippingAddress) {
        return new AgentScopeOrderEntity(orderId, productName, amount,
                newShippingAddress, orderStatus, refundRequested);
    }
}
