package com.item.platform.multiagent.agent;

import com.item.platform.multiagent.entity.AgentCardRecord;
import com.item.platform.multiagent.exception.AgentExecutionException;
import com.openai.client.OpenAIClient;
import com.openai.core.JsonValue;
import com.openai.models.responses.FunctionTool;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseIncludable;
import com.openai.models.responses.ResponseInputItem;
import com.openai.models.responses.ResponseOutputItem;
import com.openai.models.responses.ResponseStatus;
import com.openai.models.responses.ToolChoiceOptions;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * OpenAI LLM 智能体适配器。
 */
public final class OpenAiLLMAgent implements LLMAgent {
    private static final FunctionTool.Parameters NO_ARGUMENTS = FunctionTool.Parameters.builder()
            .putAdditionalProperty("type", JsonValue.from("object"))
            .putAdditionalProperty("properties", JsonValue.from(Map.of()))
            .putAdditionalProperty("additionalProperties", JsonValue.from(false))
            .build();

    private final OpenAIClient client;
    private final String model;

    /**
     * 创建 OpenAI LLM 智能体。
     *
     * @param client OpenAI 客户端
     * @param model 模型名称
     */
    public OpenAiLLMAgent(OpenAIClient client, String model) {
        this.client = client;
        this.model = model;
    }

    /**
     * 返回 OpenAI 客户端。
     */
    public OpenAIClient client() {
        return client;
    }

    /**
     * 返回模型名称。
     */
    public String model() {
        return model;
    }

    /**
     * 调用 OpenAI 模型，并在有转接能力时声明可用工具。
     *
     * @param agent 当前处理消息的智能体
     * @param input 输入消息
     * @return 模型输出列表
     */
    @Override
    public List<ResponseOutputItem> invoke(AgentCardRecord agent, List<ResponseInputItem> input) {
        var request = ResponseCreateParams.builder()
                .model(model).instructions(agent.instructions()).inputOfResponse(input).store(false);
        if (!agent.handoffs().isEmpty()) {
            request.toolChoice(ToolChoiceOptions.REQUIRED).parallelToolCalls(false)
                    .addInclude(ResponseIncludable.REASONING_ENCRYPTED_CONTENT);
            for (var target : agent.handoffs()) {
                request.addTool(FunctionTool.builder().name(target.toolName())
                        .description(target.description()).parameters(NO_ARGUMENTS).strict(true).build());
            }
        }
        var response = client.responses().create(request.build());
        if (!ResponseStatus.COMPLETED.equals(response.statusOrThrow())) {
            throw new AgentExecutionException("Incomplete OpenAI response");
        }
        return response.outputOrThrow();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof OpenAiLLMAgent other)) {
            return false;
        }
        return Objects.equals(client, other.client) && Objects.equals(model, other.model);
    }

    @Override
    public int hashCode() {
        return Objects.hash(client, model);
    }

    @Override
    public String toString() {
        return "OpenAiLLMAgent[client=" + client + ", model=" + model + "]";
    }
}
