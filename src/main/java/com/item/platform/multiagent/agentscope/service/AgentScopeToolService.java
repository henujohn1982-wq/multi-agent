package com.item.platform.multiagent.agentscope.service;

import com.item.platform.multiagent.agentscope.context.AgentScopeExecutionContext;
import com.item.platform.multiagent.agentscope.context.AgentScopeExecutionContextHolder;
import com.item.platform.multiagent.agentscope.entity.AgentScopeInventoryEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderStatus;
import com.item.platform.multiagent.agentscope.repository.AgentScopeInventoryRepository;
import com.item.platform.multiagent.agentscope.repository.AgentScopeOrderRepository;
import com.item.platform.multiagent.agentscope.repository.AgentScopePurchaseDraftRepository;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * AgentScope 工具集，供模型自主选择调用。
 */
@Service
public class AgentScopeToolService {
    private final AgentScopeOrderRepository orderRepository;
    private final AgentScopeInventoryRepository inventoryRepository;
    private final AgentScopePurchaseDraftRepository purchaseDraftRepository;
    private final AgentScopeExecutionContextHolder contextHolder;

    public AgentScopeToolService(AgentScopeOrderRepository orderRepository,
                                 AgentScopeInventoryRepository inventoryRepository,
                                 AgentScopePurchaseDraftRepository purchaseDraftRepository,
                                 AgentScopeExecutionContextHolder contextHolder) {
        this.orderRepository = orderRepository;
        this.inventoryRepository = inventoryRepository;
        this.purchaseDraftRepository = purchaseDraftRepository;
        this.contextHolder = contextHolder;
    }

    /**
     * 查询订单详情与当前状态。
     */
    @Tool(name = "query_order", description = "查询订单详情、发货状态和退款状态。下游取消或退款前必须先查单。", readOnly = true,
            concurrencySafe = true)
    public String queryOrder(RuntimeContext runtimeContext,
            @ToolParam(name = "orderId", description = "订单号，例如 10086")
            String orderId) {
        AgentScopeExecutionContext executionContext = currentContext(runtimeContext);
        executionContext.addAgent("order_query");
        Optional<AgentScopeOrderEntity> orderOptional = orderRepository.findById(orderId);
        if (orderOptional.isEmpty()) {
            return "未找到订单 " + orderId + "。";
        }
        AgentScopeOrderEntity orderEntity = orderOptional.get();
        executionContext.setQueriedOrder(orderEntity);
        return "订单 " + orderEntity.orderId() + "，商品 " + orderEntity.productName()
                + "，收货地址 " + orderEntity.shippingAddress()
                + "，状态 " + orderEntity.orderStatus().description()
                + "，退款状态 " + (orderEntity.refundRequested() ? "已申请" : "未申请") + "。";
    }

    public String queryOrder(String orderId) {
        return queryOrder(null, orderId);
    }

    /**
     * 取消未发货订单。
     */
    @Tool(name = "cancel_order", description = "取消未发货订单。调用前必须先查单。")
    public String cancelOrder(RuntimeContext runtimeContext,
            @ToolParam(name = "orderId", description = "待取消的订单号")
            String orderId) {
        AgentScopeExecutionContext executionContext = currentContext(runtimeContext);
        executionContext.addAgent("order_cancel");
        AgentScopeOrderEntity queriedOrder = executionContext.getQueriedOrder();
        if (queriedOrder == null || !queriedOrder.orderId().equals(orderId)) {
            return "请先查询订单 " + orderId + "，再执行取消订单。";
        }
        if (queriedOrder.orderStatus() == AgentScopeOrderStatus.SHIPPED) {
            return "订单 " + orderId + " 已发货，不能直接取消。";
        }
        AgentScopeOrderEntity cancelledOrder = orderRepository.save(queriedOrder.cancel());
        executionContext.setQueriedOrder(cancelledOrder);
        return "订单 " + orderId + " 已取消。";
    }

    public String cancelOrder(String orderId) {
        return cancelOrder(null, orderId);
    }

    /**
     * 为订单申请退款。
     */
    @Tool(name = "request_refund", description = "为已取消或可退款订单申请退款。调用前必须先查单，且未发货订单应先取消。")
    public String requestRefund(RuntimeContext runtimeContext,
            @ToolParam(name = "orderId", description = "待退款的订单号")
            String orderId) {
        AgentScopeExecutionContext executionContext = currentContext(runtimeContext);
        executionContext.addAgent("refund");
        AgentScopeOrderEntity queriedOrder = executionContext.getQueriedOrder();
        if (queriedOrder == null || !queriedOrder.orderId().equals(orderId)) {
            return "请先查询订单 " + orderId + "，再申请退款。";
        }
        if (queriedOrder.orderStatus() == AgentScopeOrderStatus.SHIPPED) {
            return "订单 " + orderId + " 已发货，请改走售后流程。";
        }
        if (queriedOrder.orderStatus() != AgentScopeOrderStatus.CANCELLED) {
            return "订单 " + orderId + " 还未取消，请先取消订单，再申请退款。";
        }
        AgentScopeOrderEntity refundRequestedOrder = orderRepository.save(queriedOrder.requestRefund());
        executionContext.setQueriedOrder(refundRequestedOrder);
        return "订单 " + orderId + " 已提交退款申请，金额 " + refundRequestedOrder.amount() + " 元。";
    }

    public String requestRefund(String orderId) {
        return requestRefund(null, orderId);
    }

    /**
     * 修改未发货订单的收货地址。
     */
    @Tool(name = "update_shipping_address", description = "修改未发货订单的收货地址。调用前必须先查单。")
    public String updateShippingAddress(RuntimeContext runtimeContext,
            @ToolParam(name = "orderId", description = "待修改地址的订单号")
            String orderId,
            @ToolParam(name = "shippingAddress", description = "新的收货地址")
            String shippingAddress) {
        AgentScopeExecutionContext executionContext = currentContext(runtimeContext);
        executionContext.addAgent("address_update");
        AgentScopeOrderEntity queriedOrder = executionContext.getQueriedOrder();
        if (queriedOrder == null || !queriedOrder.orderId().equals(orderId)) {
            return "请先查询订单 " + orderId + "，再修改收货地址。";
        }
        if (queriedOrder.orderStatus() != AgentScopeOrderStatus.PENDING_SHIPMENT) {
            return "订单 " + orderId + " 当前状态为 " + queriedOrder.orderStatus().description() + "，暂不支持直接修改收货地址。";
        }
        AgentScopeOrderEntity updatedOrder = orderRepository.save(queriedOrder.updateShippingAddress(shippingAddress));
        executionContext.setQueriedOrder(updatedOrder);
        return "订单 " + orderId + " 的收货地址已修改为 " + updatedOrder.shippingAddress() + "。";
    }

    public String updateShippingAddress(String orderId, String shippingAddress) {
        return updateShippingAddress(null, orderId, shippingAddress);
    }

    /**
     * 将已发货订单转人工售后。
     */
    @Tool(name = "handoff_after_sales", description = "当订单已发货、无法直接取消或退款时，转给人工售后处理。")
    public String handoffAfterSales(RuntimeContext runtimeContext,
            @ToolParam(name = "orderId", description = "需要转售后的订单号")
            String orderId) {
        AgentScopeExecutionContext executionContext = currentContext(runtimeContext);
        executionContext.addAgent("after_sales");
        executionContext.setAfterSalesHandled(true);
        return "订单 " + orderId + " 已转人工售后，请准备签收状态、物流单号和问题说明。";
    }

    public String handoffAfterSales(String orderId) {
        return handoffAfterSales(null, orderId);
    }

    /**
     * 查询仓库库存。
     */
    @Tool(name = "query_inventory", description = "查询指定仓库某个商品的可用库存。生成采购草稿前必须先查库存。", readOnly = true,
            concurrencySafe = true)
    public String queryInventory(RuntimeContext runtimeContext,
            @ToolParam(name = "warehouseName", description = "仓库名称，例如 上海")
            String warehouseName,
            @ToolParam(name = "productName", description = "商品名称，例如 iPhone 17")
            String productName) {
        AgentScopeExecutionContext executionContext = currentContext(runtimeContext);
        executionContext.addAgent("inventory_query");
        Optional<AgentScopeInventoryEntity> inventoryOptional =
                inventoryRepository.findByWarehouseAndProduct(warehouseName, productName);
        if (inventoryOptional.isEmpty()) {
            return warehouseName + "仓库暂无 " + productName + " 的库存记录。";
        }
        AgentScopeInventoryEntity inventoryEntity = inventoryOptional.get();
        executionContext.setQueriedInventory(inventoryEntity);
        return inventoryEntity.warehouseName() + "仓库 " + inventoryEntity.productName()
                + " 当前库存为 " + inventoryEntity.availableQuantity() + " 台。";
    }

    public String queryInventory(String warehouseName, String productName) {
        return queryInventory(null, warehouseName, productName);
    }

    /**
     * 生成采购申请草稿。
     */
    @Tool(name = "create_purchase_draft", description = "当库存低于目标值时生成采购申请草稿。调用前必须先查库存。")
    public String createPurchaseDraft(RuntimeContext runtimeContext,
            @ToolParam(name = "warehouseName", description = "仓库名称")
            String warehouseName,
            @ToolParam(name = "productName", description = "商品名称")
            String productName,
            @ToolParam(name = "targetQuantity", description = "希望补齐到的目标库存数量")
            Integer targetQuantity,
            @ToolParam(name = "reason", description = "生成采购申请的原因")
            String reason) {
        AgentScopeExecutionContext executionContext = currentContext(runtimeContext);
        executionContext.addAgent("purchase_draft");
        AgentScopeInventoryEntity queriedInventory = executionContext.getQueriedInventory();
        if (queriedInventory == null
                || !queriedInventory.warehouseName().equals(warehouseName)
                || !queriedInventory.productName().equals(productName)) {
            return "请先查询 " + warehouseName + "仓库 " + productName + " 的库存，再生成采购申请草稿。";
        }
        if (queriedInventory.availableQuantity() >= targetQuantity) {
            return warehouseName + "仓库 " + productName + " 库存充足，无需生成采购申请草稿。";
        }
        int purchaseQuantity = targetQuantity - queriedInventory.availableQuantity();
        var purchaseDraft = purchaseDraftRepository.create(
                warehouseName, productName, targetQuantity, purchaseQuantity, reason);
        executionContext.setPurchaseDraft(purchaseDraft);
        return "已生成采购申请草稿 " + purchaseDraft.draftId() + "，建议采购 "
                + purchaseDraft.purchaseQuantity() + " 台。";
    }

    public String createPurchaseDraft(String warehouseName, String productName,
                                      Integer targetQuantity, String reason) {
        return createPurchaseDraft(null, warehouseName, productName, targetQuantity, reason);
    }

    /**
     * 优先使用 AgentScope 运行时注入的上下文，兼容跨线程工具调用；本地演示模式回退到当前线程上下文。
     */
    private AgentScopeExecutionContext currentContext(RuntimeContext runtimeContext) {
        if (runtimeContext != null) {
            AgentScopeExecutionContext executionContext = runtimeContext.get(AgentScopeExecutionContext.class);
            if (executionContext != null) {
                return executionContext;
            }
        }
        return contextHolder.current();
    }
}
