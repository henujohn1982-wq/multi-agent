package com.item.platform.multiagent.agentscope.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.item.platform.multiagent.agentscope.agent.PlannerAgent;
import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskPlanDTO;
import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskStepDTO;
import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskAction;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskExecutionMode;
import com.item.platform.multiagent.exception.AgentExecutionException;
import io.agentscope.core.formatter.JsonSchema;
import io.agentscope.core.formatter.ResponseFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 负责生成结构化任务计划。
 */
@Service
public class AgentScopeTaskPlannerService {
    private final AgentScopeTaskIntentParserService intentParserService;
    private final boolean live;
    private final PlannerAgent plannerAgent;

    public AgentScopeTaskPlannerService(AgentScopeTaskIntentParserService intentParserService) {
        this(intentParserService, false, "gpt-4.1-mini", "", null);
    }

    /**
     * Spring 构造器。
     */
    @Autowired
    public AgentScopeTaskPlannerService(AgentScopeTaskIntentParserService intentParserService,
                                        @Value("${agents.agentscope.live}") boolean live,
                                        @Value("${agents.agentscope.model}") String modelName,
                                        @Value("${agents.agentscope.api-key}") String apiKey,
                                        ObjectMapper objectMapper) {
        this.intentParserService = intentParserService;
        this.live = live;
        this.plannerAgent = new PlannerAgent(live, modelName, apiKey, objectMapper);
    }

    /**
     * 根据消息生成任务计划。
     */
    public AgentScopeTaskPlanDTO plan(String message) {
        AgentScopeTaskPlanDTO plan = live ? plannerAgent.plan(message, buildPlanResponseFormat()) : planByRule(message);
        return normalizePlan(plan, message);
    }

    private AgentScopeTaskPlanDTO planByRule(String message) {
        AgentScopeTaskIntentRecord intent = intentParserService.parse(message);
        if (intent.scenarioType() == AgentScopeScenarioType.ORDER) {
            return buildOrderPlan(message, intent);
        }
        if (intent.scenarioType() == AgentScopeScenarioType.INVENTORY) {
            return buildInventoryPlan(message, intent);
        }
        return new AgentScopeTaskPlanDTO(null, message, null, null, null, null, null, List.of());
    }

    private AgentScopeTaskPlanDTO buildOrderPlan(String message, AgentScopeTaskIntentRecord intent) {
        List<AgentScopeTaskStepDTO> steps = new ArrayList<>();
        AtomicInteger sequence = new AtomicInteger(1);
        steps.add(createStep(sequence.getAndIncrement(), AgentScopeTaskAction.QUERY_ORDER, List.of(), "先查询订单当前状态"));
        if (intent.hasAction(AgentScopeTaskAction.CANCEL_ORDER)) {
            steps.add(createStep(sequence.getAndIncrement(), AgentScopeTaskAction.CANCEL_ORDER, List.of("step-1"),
                    "用户要求在满足条件时取消订单"));
        }
        if (intent.hasAction(AgentScopeTaskAction.REQUEST_REFUND)) {
            String dependsOn = intent.hasAction(AgentScopeTaskAction.CANCEL_ORDER) ? "step-2" : "step-1";
            steps.add(createStep(sequence.getAndIncrement(), AgentScopeTaskAction.REQUEST_REFUND, List.of(dependsOn),
                    "用户要求申请退款"));
        }
        if (intent.hasAction(AgentScopeTaskAction.UPDATE_SHIPPING_ADDRESS)) {
            steps.add(createStep(sequence.getAndIncrement(), AgentScopeTaskAction.UPDATE_SHIPPING_ADDRESS, List.of("step-1"),
                    "用户要求修改收货地址"));
        }
        return new AgentScopeTaskPlanDTO(
                AgentScopeScenarioType.ORDER,
                message,
                intent.orderId(),
                null,
                null,
                null,
                intent.shippingAddress(),
                steps);
    }

    private AgentScopeTaskPlanDTO buildInventoryPlan(String message, AgentScopeTaskIntentRecord intent) {
        List<AgentScopeTaskStepDTO> steps = new ArrayList<>();
        steps.add(createStep(1, AgentScopeTaskAction.QUERY_INVENTORY, List.of(), "先查询当前库存"));
        if (intent.hasAction(AgentScopeTaskAction.CREATE_PURCHASE_DRAFT)) {
            steps.add(createStep(2, AgentScopeTaskAction.CREATE_PURCHASE_DRAFT, List.of("step-1"),
                    "库存不足阈值时生成采购申请草稿"));
        }
        return new AgentScopeTaskPlanDTO(
                AgentScopeScenarioType.INVENTORY,
                message,
                null,
                intent.warehouseName(),
                intent.productName(),
                intent.stockThreshold(),
                null,
                steps);
    }

    private AgentScopeTaskPlanDTO normalizePlan(AgentScopeTaskPlanDTO plan, String message) {
        if (plan == null) {
            throw new AgentExecutionException("未生成可执行计划");
        }
        List<AgentScopeTaskStepDTO> steps = plan.steps() == null ? List.of() : plan.steps();
        List<AgentScopeTaskStepDTO> normalizedSteps = new ArrayList<>(steps.size());
        AtomicInteger index = new AtomicInteger(1);
        for (AgentScopeTaskStepDTO step : steps) {
            if (step == null || step.action() == null) {
                continue;
            }
            String stepId = step.stepId() == null || step.stepId().isBlank()
                    ? "step-" + index.get()
                    : step.stepId();
            normalizedSteps.add(new AgentScopeTaskStepDTO(
                    stepId,
                    step.action(),
                    step.dependsOn(),
                    step.executionMode(),
                    step.reasoning()));
            index.incrementAndGet();
        }
        return new AgentScopeTaskPlanDTO(
                plan.scenarioType(),
                plan.goal() == null || plan.goal().isBlank() ? message : plan.goal(),
                emptyToNull(plan.orderId()),
                emptyToNull(plan.warehouseName()),
                emptyToNull(plan.productName()),
                plan.stockThreshold(),
                emptyToNull(plan.shippingAddress()),
                normalizedSteps);
    }

    private AgentScopeTaskStepDTO createStep(int index,
                                             AgentScopeTaskAction action,
                                             List<String> dependsOn,
                                             String reasoning) {
        return new AgentScopeTaskStepDTO("step-" + index, action, dependsOn, AgentScopeTaskExecutionMode.SERIAL, reasoning);
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private ResponseFormat buildPlanResponseFormat() {
        return ResponseFormat.jsonSchema(JsonSchema.builder()
                .name("agent_task_plan")
                .description("结构化任务计划")
                .strict(true)
                .schema(buildPlanSchema())
                .build());
    }

    /**
     * 构建任务计划响应 schema。
     */
    Map<String, Object> buildPlanSchema() {
        Map<String, Object> planProperties = new LinkedHashMap<>();
        planProperties.put("scenarioType", Map.of(
                "type", "string",
                "enum", List.of("ORDER", "INVENTORY")));
        planProperties.put("goal", Map.of("type", "string"));
        planProperties.put("orderId", Map.of("type", List.of("string", "null")));
        planProperties.put("warehouseName", Map.of("type", List.of("string", "null")));
        planProperties.put("productName", Map.of("type", List.of("string", "null")));
        planProperties.put("stockThreshold", Map.of("type", List.of("integer", "null")));
        planProperties.put("shippingAddress", Map.of("type", List.of("string", "null")));
        planProperties.put("steps", Map.of(
                "type", "array",
                "items", Map.of(
                        "type", "object",
                        "additionalProperties", false,
                        "properties", Map.of(
                                "stepId", Map.of("type", "string"),
                                "action", Map.of(
                                        "type", "string",
                                        "enum", List.of(
                                                "QUERY_ORDER",
                                                "CANCEL_ORDER",
                                                "REQUEST_REFUND",
                                                "UPDATE_SHIPPING_ADDRESS",
                                                "QUERY_INVENTORY",
                                                "CREATE_PURCHASE_DRAFT")),
                                "dependsOn", Map.of(
                                        "type", "array",
                                        "items", Map.of("type", "string")),
                                "executionMode", Map.of(
                                        "type", "string",
                                        "enum", List.of("SERIAL", "PARALLEL")),
                                "reasoning", Map.of("type", "string")),
                        "required", List.of("stepId", "action", "dependsOn", "executionMode", "reasoning"))));
        return Map.of(
                "type", "object",
                "additionalProperties", false,
                "properties", planProperties,
                "required", List.copyOf(planProperties.keySet()));
    }
}
