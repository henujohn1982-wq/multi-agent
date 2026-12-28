package com.item.platform.multiagent.agentscope.context;

import com.item.platform.multiagent.exception.AgentExecutionException;
import org.springframework.stereotype.Service;

/**
 * 维护单次请求的执行上下文，供工具调用记录链路。
 */
@Service
public class AgentScopeExecutionContextHolder {
    private final ThreadLocal<AgentScopeExecutionContext> contextThreadLocal = new ThreadLocal<>();

    /**
     * 初始化当前请求上下文。
     */
    public void start(String message) {
        contextThreadLocal.set(new AgentScopeExecutionContext(message));
    }

    /**
     * 获取当前请求上下文。
     */
    public AgentScopeExecutionContext current() {
        AgentScopeExecutionContext context = contextThreadLocal.get();
        if (context == null) {
            throw new AgentExecutionException("当前没有可用的 AgentScope 执行上下文");
        }
        return context;
    }

    /**
     * 清理当前请求上下文。
     */
    public void clear() {
        contextThreadLocal.remove();
    }
}
