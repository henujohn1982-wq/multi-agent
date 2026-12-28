package com.item.platform.multiagent.agentscope.service;

import com.item.platform.multiagent.agentscope.context.AgentScopeExecutionContext;
import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskPlanDTO;
import com.item.platform.multiagent.agentscope.entity.AgentScopeInventoryEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderStatus;
import com.item.platform.multiagent.agentscope.entity.AgentScopePurchaseDraftEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskAction;
import com.item.platform.multiagent.exception.AgentExecutionException;
import org.springframework.stereotype.Service;

/**
 * 根据工具执行结果生成最终答复。
 */
@Service
public class AgentScopeAnswerService {

    /**
     * 组装最终答复。
     */
    public String buildAnswer(AgentScopeTaskPlanDTO plan, AgentScopeExecutionContext context) {
        if (plan.scenarioType() == AgentScopeScenarioType.ORDER) {
            return buildOrderAnswer(plan, context);
        }
        if (plan.scenarioType() == AgentScopeScenarioType.INVENTORY) {
            return buildInventoryAnswer(plan, context);
        }
        throw new AgentExecutionException("暂不支持当前 AgentScope 场景");
    }

    /**
     * 生成订单场景答复。
     */
    private String buildOrderAnswer(AgentScopeTaskPlanDTO plan, AgentScopeExecutionContext context) {
        AgentScopeOrderEntity orderEntity = context.getQueriedOrder();
        if (orderEntity == null) {
            throw new AgentExecutionException("AgentScope 未完成订单查询");
        }
        StringBuilder answer = new StringBuilder("已查询订单 ")
                .append(orderEntity.orderId())
                .append("：商品为")
                .append(orderEntity.productName())
                .append("，收货地址为")
                .append(orderEntity.shippingAddress())
                .append("，当前状态为")
                .append(orderEntity.orderStatus().description())
                .append("。");
        if (plan.steps().size() == 1 && plan.hasAction(AgentScopeTaskAction.QUERY_ORDER)) {
            return answer.append("如需继续处理，请补充具体动作，例如取消订单、申请退款或修改收货地址。").toString();
        }
        if (orderEntity.orderStatus() == AgentScopeOrderStatus.SHIPPED || context.isAfterSalesHandled()) {
            return answer.append("订单已发货，已转人工售后继续处理。").toString();
        }
        if (plan.hasAction(AgentScopeTaskAction.UPDATE_SHIPPING_ADDRESS) && plan.shippingAddressOptional().isPresent()) {
            answer.append("已为你更新收货地址。");
        }
        if (plan.hasAction(AgentScopeTaskAction.CANCEL_ORDER)
                && orderEntity.orderStatus() == AgentScopeOrderStatus.CANCELLED) {
            answer.append("已为你取消订单。");
        }
        if (plan.hasAction(AgentScopeTaskAction.REQUEST_REFUND) && orderEntity.refundRequested()) {
            answer.append("已提交退款申请，退款金额 ")
                    .append(orderEntity.amount())
                    .append(" 元，预计 1-3 个工作日原路退回。");
        }
        return answer.toString();
    }

    /**
     * 生成库存场景答复。
     */
    private String buildInventoryAnswer(AgentScopeTaskPlanDTO plan, AgentScopeExecutionContext context) {
        AgentScopeInventoryEntity inventoryEntity = context.getQueriedInventory();
        if (inventoryEntity == null) {
            throw new AgentExecutionException("AgentScope 未完成库存查询");
        }
        StringBuilder answer = new StringBuilder()
                .append("已查询")
                .append(inventoryEntity.warehouseName())
                .append("仓库 ")
                .append(inventoryEntity.productName())
                .append(" 库存，当前可用 ")
                .append(inventoryEntity.availableQuantity())
                .append(" 台。");
        AgentScopePurchaseDraftEntity purchaseDraft = context.getPurchaseDraft();
        if (purchaseDraft != null) {
            return answer.append("库存低于 ")
                    .append(purchaseDraft.targetQuantity())
                    .append(" 台，已生成采购申请草稿 ")
                    .append(purchaseDraft.draftId())
                    .append("，建议采购 ")
                    .append(purchaseDraft.purchaseQuantity())
                    .append(" 台。")
                    .toString();
        }
        if (plan.hasAction(AgentScopeTaskAction.CREATE_PURCHASE_DRAFT) && plan.stockThresholdOptional().isPresent()) {
            return answer.append("当前库存未低于阈值，无需生成采购申请草稿。").toString();
        }
        return answer.append("如需补货，请补充阈值或直接要求生成采购申请草稿。").toString();
    }
}
