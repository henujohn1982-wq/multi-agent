package com.item.platform.multiagent.agentscope.service;

import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskPlanDTO;
import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskStepDTO;
import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskAction;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskExecutionMode;
import com.item.platform.multiagent.agentscope.repository.AgentScopeOrderRepository;
import com.item.platform.multiagent.exception.InvalidAgentRequestException;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AgentScopeOrderServiceTest {
    private final AgentScopeOrderService service = new AgentScopeOrderService(new AgentScopeOrderRepository());

    @Test
    void cancelsAndRequestsRefundForPendingShipmentOrder() {
        var result = service.executeOrderWorkflow("帮我查询订单 10086，如果还没有发货就取消订单，并申请退款。");

        assertThat(result.mode()).isEqualTo("demo");
        assertThat(result.agents()).containsExactly("coordinator", "order_query", "order_cancel", "refund");
        assertThat(result.answer()).contains("订单 10086", "收货地址", "取消订单", "退款申请");
    }

    @Test
    void routesToAfterSalesWhenOrderAlreadyShipped() {
        var result = service.executeOrderWorkflow("帮我查询订单 10010，如果还没有发货就取消订单，并申请退款。");

        assertThat(result.agents()).containsExactly("coordinator", "order_query", "after_sales");
        assertThat(result.answer()).contains("已发货", "转人工售后");
    }

    @Test
    void rejectsMessageWithoutOrderId() {
        assertThatThrownBy(() -> service.executeOrderWorkflow("请帮我取消未发货订单并退款"))
                .isInstanceOf(InvalidAgentRequestException.class)
                .hasMessageContaining("订单号");
    }

    @Test
    void keepsOnlyQueryAndFollowUpAsGenericWorkflow() {
        var result = service.executeOrderWorkflow("帮我查询订单 10086");

        assertThat(result.agents()).containsExactly("coordinator", "order_query");
        assertThat(result.answer()).contains("待发货", "补充具体动作");
    }

    @Test
    void createsPurchaseDraftWhenInventoryIsBelowThreshold() {
        var result = service.executeTaskWorkflow("帮我查询上海仓库 iPhone 17 的库存，如果不足 100 台，就生成采购申请草稿");

        assertThat(result.mode()).isEqualTo("demo");
        assertThat(result.agents()).containsExactly("coordinator", "inventory_query", "purchase_draft");
        assertThat(result.answer()).contains("上海仓库", "iPhone 17", "68 台", "采购申请草稿");
    }

    @Test
    void updatesShippingAddressByIntentAction() {
        var result = service.executeTaskWorkflow("帮我查询订单 10086，并把收货地址改为上海市浦东新区世纪大道 100 号");

        assertThat(result.agents()).containsExactly("coordinator", "order_query", "address_update");
        assertThat(result.answer()).contains("订单 10086", "上海市浦东新区世纪大道 100 号", "更新收货地址");
    }

    @Test
    void completesOrderCancellationAndRefundWhenAgentOnlyQueriedOrder() {
        AgentScopeTaskPlanDTO plan = new AgentScopeTaskPlanDTO(
                AgentScopeScenarioType.ORDER,
                "帮我查询订单 10086，如果还没有发货就取消订单，并申请退款。",
                "10086",
                null,
                null,
                null,
                null,
                List.of(
                        step("step-1", AgentScopeTaskAction.QUERY_ORDER),
                        step("step-2", AgentScopeTaskAction.CANCEL_ORDER, "step-1"),
                        step("step-3", AgentScopeTaskAction.REQUEST_REFUND, "step-2")));

        var result = service.executePlan(plan);

        assertThat(result.agents()).containsExactly("coordinator", "order_query", "order_cancel", "refund");
        assertThat(result.answer()).contains("取消订单", "退款申请");
    }

    @Test
    void routesShippedOrderToAfterSalesWhenAgentDidNotContinue() {
        AgentScopeTaskPlanDTO plan = new AgentScopeTaskPlanDTO(
                AgentScopeScenarioType.ORDER,
                "帮我查询订单 10010，如果还没有发货就取消订单，并申请退款。",
                "10010",
                null,
                null,
                null,
                null,
                List.of(
                        step("step-1", AgentScopeTaskAction.QUERY_ORDER),
                        step("step-2", AgentScopeTaskAction.CANCEL_ORDER, "step-1"),
                        step("step-3", AgentScopeTaskAction.REQUEST_REFUND, "step-2")));

        var result = service.executePlan(plan);

        assertThat(result.agents()).containsExactly("coordinator", "order_query", "after_sales");
        assertThat(result.answer()).contains("转人工售后");
    }

    @Test
    void updatesAddressWhenIntentContainsAddressAction() {
        AgentScopeTaskPlanDTO plan = new AgentScopeTaskPlanDTO(
                AgentScopeScenarioType.ORDER,
                "帮我查询订单 10086，并把收货地址改为上海市浦东新区世纪大道 100 号",
                "10086",
                null,
                null,
                null,
                "上海市浦东新区世纪大道 100 号",
                List.of(
                        step("step-1", AgentScopeTaskAction.QUERY_ORDER),
                        step("step-2", AgentScopeTaskAction.UPDATE_SHIPPING_ADDRESS, "step-1")));

        var result = service.executePlan(plan);

        assertThat(result.agents()).containsExactly("coordinator", "order_query", "address_update");
        assertThat(result.answer()).contains("上海市浦东新区世纪大道 100 号", "更新收货地址");
    }

    @Test
    void infersCancellationAsRefundPrerequisite() {
        AgentScopeTaskPlanDTO plan = new AgentScopeTaskPlanDTO(
                AgentScopeScenarioType.ORDER,
                "帮我查询订单 10086，并申请退款",
                "10086",
                null,
                null,
                null,
                null,
                List.of(
                        step("step-1", AgentScopeTaskAction.QUERY_ORDER),
                        step("step-2", AgentScopeTaskAction.REQUEST_REFUND, "step-1")));

        var result = service.executePlan(plan);

        assertThat(result.agents()).containsExactly("coordinator", "order_query", "order_cancel", "refund");
        assertThat(result.answer()).contains("退款申请");
    }

    private AgentScopeTaskStepDTO step(String stepId, AgentScopeTaskAction action, String... dependsOn) {
        return new AgentScopeTaskStepDTO(
                stepId,
                action,
                List.of(dependsOn),
                AgentScopeTaskExecutionMode.SERIAL,
                "test");
    }
}
