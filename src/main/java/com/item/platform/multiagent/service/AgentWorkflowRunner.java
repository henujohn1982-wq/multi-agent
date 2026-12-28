package com.item.platform.multiagent.service;

import com.item.platform.multiagent.agent.AgentFactory;
import com.item.platform.multiagent.agent.LLMAgent;
import com.item.platform.multiagent.entity.AgentCardRecord;
import com.item.platform.multiagent.exception.AgentExecutionException;
import com.item.platform.multiagent.response.AgentResponseRecord;
import com.openai.models.responses.ResponseFunctionToolCall;
import com.openai.models.responses.ResponseInputItem;
import com.openai.models.responses.ResponseOutputItem;
import com.openai.models.responses.ResponseOutputText;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 负责执行客服分诊与专家回复流程。
 */
@Component
public class AgentWorkflowRunner {

    private final AgentCardRecord triageAgent;

    /**
     * @param agentFactory 智能体注册工厂
     */
    public AgentWorkflowRunner(AgentFactory agentFactory) {
        this.triageAgent = agentFactory.discover("triage");
    }

    /**
     * 执行一轮完整的分诊与回复流程。
     *
     * @param message 用户输入
     * @param llmAgent 当前使用的模型智能体
     * @param live    是否为真实模型
     * @return 执行结果
     */
    public AgentResponseRecord executeWorkflow(String message, LLMAgent llmAgent, boolean live) {
        ResponseInputItem userInput = buildUserInput(message);
        List<ResponseOutputItem> decisions = llmAgent.invoke(triageAgent, List.of(userInput));

        ResponseFunctionToolCall handoffCall = resolveHandoffCall(decisions);
        AgentCardRecord specialist = triageAgent.resolve(handoffCall.nameOrThrow());
        List<ResponseInputItem> history = buildHistory(userInput, decisions, specialist, handoffCall.callIdOrThrow());
        List<ResponseOutputItem> output = llmAgent.invoke(specialist, history);
        String answer = extractAnswer(output);

        if (answer.isBlank() || output.stream().anyMatch(ResponseOutputItem::isFunctionCall)) {
            throw new AgentExecutionException("Incomplete specialist answer");
        }
        return new AgentResponseRecord(live, List.of(triageAgent.name(), specialist.name()), answer);
    }

    /**
     * 构造用户消息输入。
     */
    private ResponseInputItem buildUserInput(String message) {
        return ResponseInputItem.ofMessage(ResponseInputItem.Message.builder()
                .role(ResponseInputItem.Message.Role.USER)
                .addInputTextContent(message)
                .build());
    }

    /**
     * 从分诊结果中解析唯一的转接目标。
     */
    private ResponseFunctionToolCall resolveHandoffCall(List<ResponseOutputItem> decisions) {
        List<ResponseFunctionToolCall> calls = decisions.stream()
                .flatMap(item -> item.functionCall().stream())
                .toList();
        if (calls.size() != 1) {
            throw new AgentExecutionException("Expected exactly one handoff");
        }
        return calls.getFirst();
    }

    /**
     * 构造专家智能体的上下文历史。
     * <p>
     * 这里显式回放用户消息、分诊推理和工具调用结果，避免依赖服务端会话状态。
     */
    private List<ResponseInputItem> buildHistory(
            ResponseInputItem userInput,
            List<ResponseOutputItem> decisions,
            AgentCardRecord specialist,
            String callId
    ) {
        List<ResponseInputItem> history = new ArrayList<>();
        history.add(userInput);

        for (ResponseOutputItem item : decisions) {
            item.reasoning().ifPresent(reasoning -> history.add(ResponseInputItem.ofReasoning(reasoning)));
            item.functionCall().ifPresent(functionCall -> history.add(ResponseInputItem.ofFunctionCall(functionCall)));
        }

        history.add(ResponseInputItem.ofFunctionCallOutput(ResponseInputItem.FunctionCallOutput.builder()
                .callId(callId)
                .output("已转接至 " + specialist.name())
                .build()));
        return history;
    }

    /**
     * 提取专家智能体返回的文本内容。
     */
    private String extractAnswer(List<ResponseOutputItem> output) {
        return output.stream()
                .flatMap(item -> item.message().stream())
                .flatMap(message -> message.contentOrThrow().stream())
                .flatMap(content -> content.outputText().stream())
                .map(ResponseOutputText::textOrThrow)
                .collect(Collectors.joining("\n"))
                .strip();
    }
}
