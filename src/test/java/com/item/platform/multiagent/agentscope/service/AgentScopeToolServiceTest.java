package com.item.platform.multiagent.agentscope.service;

import com.item.platform.multiagent.agentscope.context.AgentScopeExecutionContext;
import com.item.platform.multiagent.agentscope.context.AgentScopeExecutionContextHolder;
import com.item.platform.multiagent.agentscope.repository.AgentScopeInventoryRepository;
import com.item.platform.multiagent.agentscope.repository.AgentScopeOrderRepository;
import com.item.platform.multiagent.agentscope.repository.AgentScopePurchaseDraftRepository;
import io.agentscope.core.agent.RuntimeContext;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AgentScopeToolServiceTest {

    @Test
    void usesRuntimeContextWhenThreadLocalContextIsUnavailable() {
        AgentScopeToolService toolService = new AgentScopeToolService(
                new AgentScopeOrderRepository(),
                new AgentScopeInventoryRepository(),
                new AgentScopePurchaseDraftRepository(),
                new AgentScopeExecutionContextHolder());
        AgentScopeExecutionContext executionContext = new AgentScopeExecutionContext("query inventory");
        RuntimeContext runtimeContext = RuntimeContext.builder()
                .userId("test-user")
                .sessionId("test-session")
                .build();
        runtimeContext.put(AgentScopeExecutionContext.class, executionContext);

        String result = toolService.queryInventory(runtimeContext, "上海", "iPhone 17");

        assertThat(result).contains("上海仓库", "iPhone 17", "68");
        assertThat(executionContext.agents()).containsExactly("coordinator", "inventory_query");
        assertThat(executionContext.queriedInventory()).isNotNull();
    }
}
