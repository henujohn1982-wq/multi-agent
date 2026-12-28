package com.item.platform.multiagent.service;

import com.item.platform.multiagent.agent.DemoSupportAgent;
import com.item.platform.multiagent.agent.LLMAgent;
import com.item.platform.multiagent.agent.OpenAiLLMAgent;
import com.item.platform.multiagent.exception.AgentExecutionException;
import com.item.platform.multiagent.response.AgentResponseRecord;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.core.Timeout;
import com.openai.errors.OpenAIException;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * OpenAI 客服工作流服务。
 */
@Service
public class OpenAiSupportService {
    private final AgentWorkflowRunner workflowRunner;
    private final boolean live;
    private final OpenAIClient client;
    private final LLMAgent llmAgent;

    /**
     * @param workflowRunner 分诊执行器
     * @param live      是否启用真实模型
     * @param modelName OpenAI 模型名
     * @param key       OpenAI API Key
     */
    public OpenAiSupportService(AgentWorkflowRunner workflowRunner, @Value("${agents.openai.live}") boolean live,
                                @Value("${agents.openai.model}") String modelName,
                                @Value("${agents.openai.api-key}") String key) {
        this.workflowRunner = workflowRunner;
        this.live = live;
        this.client = createClient(live, key);
        this.llmAgent = createLLMAgent(live, modelName);
    }

    /**
     * 返回当前是否启用真实模型。
     */
    public boolean isLive() {
        return live;
    }

    /**
     * 执行客服分诊流程。
     *
     * @param message 用户输入
     * @return 分诊结果
     */
    public AgentResponseRecord executeSupportWorkflow(String message) {
        validateLiveClient();
        try {
            return workflowRunner.executeWorkflow(message, llmAgent, live);
        } catch (OpenAIException e) {
            throw new AgentExecutionException("OpenAI request failed", e);
        }
    }

    /**
     * 关闭底层客户端资源。
     */
    @PreDestroy
    void close() {
        if (client != null) {
            client.close();
        }
    }

    /**
     * 创建 OpenAI 客户端。
     * <p>
     * 使用单个共享连接池，并限制请求超时与重试次数，避免请求堆积。
     */
    private OpenAIClient createClient(boolean live, String key) {
        if (!live || key.isBlank()) {
            return null;
        }
        return OpenAIOkHttpClient.builder()
                .apiKey(key)
                .timeout(Timeout.builder().request(Duration.ofSeconds(45)).build())
                .maxRetries(0)
                .build();
    }

    /**
     * 根据运行模式选择真实模型或演示模型。
     */
    private LLMAgent createLLMAgent(boolean live, String modelName) {
        return live ? new OpenAiLLMAgent(client, modelName) : new DemoSupportAgent();
    }

    /**
     * 在真实模式下校验客户端是否已正确初始化。
     */
    private void validateLiveClient() {
        if (live && client == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "未设置 OPENAI_API_KEY");
        }
    }
}
