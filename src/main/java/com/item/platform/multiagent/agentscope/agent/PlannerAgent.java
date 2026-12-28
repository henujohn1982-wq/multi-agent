package com.item.platform.multiagent.agentscope.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.item.platform.multiagent.agentscope.dto.AgentScopeTaskPlanDTO;
import com.item.platform.multiagent.exception.AgentExecutionException;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.SystemMessage;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.UserMessage;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.formatter.ResponseFormat;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * 负责调用大模型生成结构化任务计划。
 */
@Slf4j
public class PlannerAgent {
    private static final Duration PLANNING_TIMEOUT = Duration.ofSeconds(60);
    private static final String PLANNER_PROMPT = """
            你是企业任务规划器。你的职责不是执行，而是把用户需求规划成结构化步骤。
            必须遵守：
            1. 只规划以下动作：QUERY_ORDER、CANCEL_ORDER、REQUEST_REFUND、UPDATE_SHIPPING_ADDRESS、QUERY_INVENTORY、CREATE_PURCHASE_DRAFT。
            2. 输出必须是 JSON 对象，且不要输出任何额外解释。
            3. 每个 step 必须包含：stepId、action、dependsOn、executionMode、reasoning。
            4. 对订单场景：
               - 查询类请求至少包含 QUERY_ORDER。
               - 修改收货地址前必须先 QUERY_ORDER。
               - 申请退款时，如果订单可能未取消，允许直接规划 REQUEST_REFUND；后端会做前置校验。
               - 已发货订单不要规划 CANCEL_ORDER、REQUEST_REFUND、UPDATE_SHIPPING_ADDRESS 作为已完成事实，只表达用户意图。
            5. 对库存场景：
               - 查询库存至少包含 QUERY_INVENTORY。
               - 生成采购草稿前必须依赖 QUERY_INVENTORY。
            6. 当前系统只支持 ORDER 和 INVENTORY 两类场景。
            7. executionMode 当前优先使用 SERIAL，只有完全独立的只读步骤才可用 PARALLEL。
            """;

    private final ObjectMapper objectMapper;
    private final OpenAIChatModel planningModel;

    public PlannerAgent(boolean live, String modelName, String apiKey, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper == null ? new ObjectMapper() : objectMapper;
        this.planningModel = live && apiKey != null && !apiKey.isBlank()
                ? OpenAIChatModel.builder().apiKey(apiKey).modelName(modelName).build()
                : null;
    }

    /**
     * 调用大模型生成任务计划。
     *
     * @param message 用户输入
     * @param responseFormat 结构化响应约束
     * @return 结构化任务计划
     */
    public AgentScopeTaskPlanDTO plan(String message, ResponseFormat responseFormat) {
        if (planningModel == null) {
            throw new AgentExecutionException("未设置 AgentScope 规划模型");
        }
        List<Msg> messages = List.of(new SystemMessage(PLANNER_PROMPT), new UserMessage(message));
        GenerateOptions options = GenerateOptions.builder()
                .stream(false)
                .temperature(0.1d)
                .responseFormat(responseFormat)
                .build();
        try {
            List<ChatResponse> responses = planningModel.stream(messages, List.of(), options)
                    .collectList()
                    .block(PLANNING_TIMEOUT);
            String content = extractText(responses);
            if (content == null || content.isBlank()) {
                throw new AgentExecutionException("AgentScope 规划模型未返回有效计划");
            }
            return objectMapper.readValue(content, AgentScopeTaskPlanDTO.class);
        } catch (JsonProcessingException e) {
            log.error(e.getMessage(), e);
            throw new AgentExecutionException("AgentScope 规划结果解析失败", e);
        } catch (RuntimeException e) {
            log.error(e.getMessage(), e);
            throw new AgentExecutionException("AgentScope planning failed", e);
        }
    }

    private String extractText(List<ChatResponse> responses) {
        if (responses == null || responses.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (ChatResponse response : responses) {
            if (response == null || response.getContent() == null) {
                continue;
            }
            for (ContentBlock contentBlock : response.getContent()) {
                if (contentBlock instanceof TextBlock textBlock) {
                    builder.append(textBlock.getText());
                }
            }
        }
        return builder.toString();
    }
}
