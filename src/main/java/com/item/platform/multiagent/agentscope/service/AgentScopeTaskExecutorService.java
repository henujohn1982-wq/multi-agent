package com.item.platform.multiagent.agentscope.service;

import com.item.platform.multiagent.agentscope.context.AgentScopeExecutionContext;
import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskPlanDTO;
import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskStepDTO;
import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderStatus;
import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskAction;
import com.item.platform.multiagent.exception.AgentExecutionException;
import io.agentscope.core.agent.RuntimeContext;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * 按结构化计划执行任务，并负责校验与状态控制。
 */
@Service
public class AgentScopeTaskExecutorService {
    private final AgentScopeToolService toolService;

    public AgentScopeTaskExecutorService(AgentScopeToolService toolService) {
        this.toolService = toolService;
    }

    /**
     * 执行结构化任务计划。
     */
    public void execute(AgentScopeTaskPlanDTO plan, AgentScopeExecutionContext context) {
        RuntimeContext runtimeContext = buildRuntimeContext(context);
        List<AgentScopeTaskStepDTO> pendingSteps = new ArrayList<>(plan.steps());
        Set<String> completedSteps = new LinkedHashSet<>();
        while (!pendingSteps.isEmpty()) {
            List<AgentScopeTaskStepDTO> readySteps = collectReadySteps(pendingSteps, completedSteps);
            if (readySteps.isEmpty()) {
                throw new AgentExecutionException("任务计划存在循环依赖或缺失前置步骤");
            }
            for (AgentScopeTaskStepDTO step : readySteps) {
                executeStep(plan, step, context, runtimeContext);
                completedSteps.add(step.stepId());
                pendingSteps.remove(step);
            }
        }
    }

    private void executeStep(AgentScopeTaskPlanDTO plan,
                             AgentScopeTaskStepDTO step,
                             AgentScopeExecutionContext context,
                             RuntimeContext runtimeContext) {
        if (plan.scenarioType() == AgentScopeScenarioType.ORDER) {
            executeOrderStep(plan, step, context, runtimeContext);
            return;
        }
        executeInventoryStep(plan, step, context, runtimeContext);
    }

    private void executeOrderStep(AgentScopeTaskPlanDTO plan,
                                  AgentScopeTaskStepDTO step,
                                  AgentScopeExecutionContext context,
                                  RuntimeContext runtimeContext) {
        String orderId = requiredValue(plan.orderId(), "订单号");
        AgentScopeOrderEntity orderEntity = ensureOrderLoaded(context, runtimeContext, orderId);
        if (orderEntity == null) {
            throw new AgentExecutionException("未找到订单 " + orderId);
        }
        if (requiresAfterSales(step.action(), orderEntity)) {
            if (!context.isAfterSalesHandled()) {
                toolService.handoffAfterSales(runtimeContext, orderId);
            }
            return;
        }
        switch (step.action()) {
            case QUERY_ORDER -> {
                // 前面已统一查询。
            }
            case CANCEL_ORDER -> {
                if (orderEntity.orderStatus() != AgentScopeOrderStatus.CANCELLED) {
                    toolService.cancelOrder(runtimeContext, orderId);
                }
            }
            case REQUEST_REFUND -> {
                AgentScopeOrderEntity currentOrder = context.getQueriedOrder();
                if (currentOrder != null && currentOrder.orderStatus() == AgentScopeOrderStatus.PENDING_SHIPMENT) {
                    toolService.cancelOrder(runtimeContext, orderId);
                    currentOrder = context.getQueriedOrder();
                }
                if (currentOrder != null
                        && currentOrder.orderStatus() == AgentScopeOrderStatus.CANCELLED
                        && !currentOrder.refundRequested()) {
                    toolService.requestRefund(runtimeContext, orderId);
                }
            }
            case UPDATE_SHIPPING_ADDRESS -> {
                String shippingAddress = requiredValue(plan.shippingAddress(), "收货地址");
                if (!shippingAddress.equals(orderEntity.shippingAddress())) {
                    toolService.updateShippingAddress(runtimeContext, orderId, shippingAddress);
                }
            }
            default -> throw new AgentExecutionException("订单计划包含不支持的动作: " + step.action());
        }
    }

    private void executeInventoryStep(AgentScopeTaskPlanDTO plan,
                                      AgentScopeTaskStepDTO step,
                                      AgentScopeExecutionContext context,
                                      RuntimeContext runtimeContext) {
        switch (step.action()) {
            case QUERY_INVENTORY -> {
                if (context.getQueriedInventory() == null) {
                    toolService.queryInventory(runtimeContext,
                            requiredValue(plan.warehouseName(), "仓库名称"),
                            requiredValue(plan.productName(), "商品名称"));
                }
            }
            case CREATE_PURCHASE_DRAFT -> {
                if (context.getQueriedInventory() == null) {
                    toolService.queryInventory(runtimeContext,
                            requiredValue(plan.warehouseName(), "仓库名称"),
                            requiredValue(plan.productName(), "商品名称"));
                }
                Integer threshold = plan.stockThreshold();
                if (threshold != null
                        && context.getPurchaseDraft() == null
                        && context.getQueriedInventory() != null
                        && context.getQueriedInventory().availableQuantity() < threshold) {
                    toolService.createPurchaseDraft(runtimeContext,
                            requiredValue(plan.warehouseName(), "仓库名称"),
                            requiredValue(plan.productName(), "商品名称"),
                            threshold,
                            "库存低于安全阈值，需补货");
                }
            }
            default -> throw new AgentExecutionException("库存计划包含不支持的动作: " + step.action());
        }
    }

    private List<AgentScopeTaskStepDTO> collectReadySteps(List<AgentScopeTaskStepDTO> pendingSteps, Set<String> completedSteps) {
        List<AgentScopeTaskStepDTO> readySteps = new ArrayList<>();
        for (AgentScopeTaskStepDTO step : pendingSteps) {
            if (completedSteps.containsAll(step.dependsOn())) {
                readySteps.add(step);
            }
        }
        return readySteps;
    }

    private RuntimeContext buildRuntimeContext(AgentScopeExecutionContext context) {
        RuntimeContext runtimeContext = RuntimeContext.builder()
                .userId("local-user")
                .sessionId("task-executor")
                .build();
        runtimeContext.put(AgentScopeExecutionContext.class, context);
        return runtimeContext;
    }

    private AgentScopeOrderEntity ensureOrderLoaded(AgentScopeExecutionContext context,
                                                    RuntimeContext runtimeContext,
                                                    String orderId) {
        AgentScopeOrderEntity orderEntity = context.getQueriedOrder();
        if (orderEntity == null || !orderId.equals(orderEntity.orderId())) {
            toolService.queryOrder(runtimeContext, orderId);
            return context.getQueriedOrder();
        }
        return orderEntity;
    }

    private boolean requiresAfterSales(AgentScopeTaskAction action, AgentScopeOrderEntity orderEntity) {
        return orderEntity.orderStatus() == AgentScopeOrderStatus.SHIPPED
                && action != AgentScopeTaskAction.QUERY_ORDER;
    }

    private String requiredValue(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new AgentExecutionException("任务计划缺少" + fieldName);
        }
        return value;
    }
}
