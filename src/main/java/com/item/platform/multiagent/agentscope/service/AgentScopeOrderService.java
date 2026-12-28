package com.item.platform.multiagent.agentscope.service;

import com.item.platform.multiagent.agentscope.context.AgentScopeExecutionContext;
import com.item.platform.multiagent.agentscope.context.AgentScopeExecutionContextHolder;
import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskPlanDTO;
import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import com.item.platform.multiagent.agentscope.repository.AgentScopeInventoryRepository;
import com.item.platform.multiagent.agentscope.repository.AgentScopeOrderRepository;
import com.item.platform.multiagent.agentscope.repository.AgentScopePurchaseDraftRepository;
import com.item.platform.multiagent.exception.InvalidAgentRequestException;
import com.item.platform.multiagent.response.AgentResponseRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 基于 AgentScope 2.0 的通用业务任务服务。
 * <p>
 * 模型负责理解意图和规划，后端负责执行、校验与状态控制。
 */
@Service
public class AgentScopeOrderService {
    private final AgentScopeTaskPlannerService plannerService;
    private final AgentScopeTaskExecutorService executorService;
    private final AgentScopeExecutionContextHolder contextHolder;
    private final AgentScopeAnswerService answerService;
    private final boolean live;

    AgentScopeOrderService(AgentScopeOrderRepository orderRepository) {
        AgentScopeExecutionContextHolder executionContextHolder = new AgentScopeExecutionContextHolder();
        AgentScopeToolService toolService = new AgentScopeToolService(
                orderRepository,
                new AgentScopeInventoryRepository(),
                new AgentScopePurchaseDraftRepository(),
                executionContextHolder);
        this.plannerService = new AgentScopeTaskPlannerService(
                new AgentScopeTaskIntentParserService(),
                false,
                "gpt-4.1-mini",
                "",
                null);
        this.executorService = new AgentScopeTaskExecutorService(toolService);
        this.contextHolder = executionContextHolder;
        this.answerService = new AgentScopeAnswerService();
        this.live = false;
    }

    /**
     * Spring 构造器。
     */
    @Autowired
    public AgentScopeOrderService(AgentScopeOrderRepository orderRepository,
                                  AgentScopeInventoryRepository inventoryRepository,
                                  AgentScopePurchaseDraftRepository purchaseDraftRepository,
                                  AgentScopeTaskIntentParserService intentParserService,
                                  AgentScopeExecutionContextHolder contextHolder,
                                  @Value("${agents.agentscope.live}") boolean live,
                                  @Value("${agents.agentscope.model}") String modelName,
                                  @Value("${agents.agentscope.api-key}") String apiKey,
                                  AgentScopeAnswerService answerService) {
        AgentScopeToolService toolService = new AgentScopeToolService(
                orderRepository, inventoryRepository, purchaseDraftRepository, contextHolder);
        this.plannerService = new AgentScopeTaskPlannerService(intentParserService, live, modelName, apiKey, null);
        this.executorService = new AgentScopeTaskExecutorService(toolService);
        this.contextHolder = contextHolder;
        this.answerService = answerService == null ? new AgentScopeAnswerService() : answerService;
        this.live = live;
    }

    /**
     * 当前是否启用了真实模型。
     */
    public boolean isLive() {
        return live;
    }

    /**
     * 保留原有订单接口。
     */
    public AgentResponseRecord executeOrderWorkflow(String message) {
        AgentScopeTaskPlanDTO plan = plannerService.plan(message);
        validateOrderPlan(plan);
        return executePlan(plan);
    }

    /**
     * 通用任务入口，可覆盖订单与库存场景。
     */
    public AgentResponseRecord executeTaskWorkflow(String message) {
        AgentScopeTaskPlanDTO plan = plannerService.plan(message);
        validateTaskPlan(plan);
        return executePlan(plan);
    }

    AgentResponseRecord executePlan(AgentScopeTaskPlanDTO plan) {
        contextHolder.start(plan.goal());
        try {
            AgentScopeExecutionContext context = contextHolder.current();
            executorService.execute(plan, context);
            return new AgentResponseRecord(live, context.agents(), answerService.buildAnswer(plan, context));
        } finally {
            contextHolder.clear();
        }
    }

    private void validateOrderPlan(AgentScopeTaskPlanDTO plan) {
        validateTaskPlan(plan);
        if (!plan.orderIdOptional().isPresent()) {
            throw new InvalidAgentRequestException("请在消息中提供订单号");
        }
    }

    private void validateTaskPlan(AgentScopeTaskPlanDTO plan) {
        if (plan.scenarioType() == null) {
            throw new InvalidAgentRequestException("当前仅支持订单处理与库存补货两个场景");
        }
        if (plan.scenarioType() == AgentScopeScenarioType.ORDER) {
            if (plan.orderIdOptional().isEmpty()) {
                throw new InvalidAgentRequestException("请在消息中提供订单号");
            }
            return;
        }
        if (plan.warehouseNameOptional().isEmpty() || plan.productNameOptional().isEmpty()) {
            throw new InvalidAgentRequestException("请在消息中提供仓库和商品名称");
        }
    }
}
