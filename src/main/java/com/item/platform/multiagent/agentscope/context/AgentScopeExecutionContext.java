package com.item.platform.multiagent.agentscope.context;

import com.item.platform.multiagent.agentscope.entity.AgentScopeInventoryEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopePurchaseDraftEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * 单次 AgentScope 任务执行上下文。
 */
@Setter
@Getter
@NoArgsConstructor
public class AgentScopeExecutionContext {
    private LinkedHashSet<String> agents = new LinkedHashSet<>();
    private String message;
    private AgentScopeScenarioType scenarioType;
    private AgentScopeOrderEntity queriedOrder;
    private AgentScopeInventoryEntity queriedInventory;
    private AgentScopePurchaseDraftEntity purchaseDraft;
    private boolean afterSalesHandled;

    public AgentScopeExecutionContext(String message) {
        this.message = message;
        this.agents.add("coordinator");
    }
    public void addAgent(String agentName) {
        agents.add(agentName);
    }

    public List<String> agents() {
        return List.copyOf(agents);
    }
    public void setQueriedOrder(AgentScopeOrderEntity queriedOrder) {
        this.queriedOrder = queriedOrder;
        this.scenarioType = AgentScopeScenarioType.ORDER;
    }


    public void setQueriedInventory(AgentScopeInventoryEntity queriedInventory) {
        this.queriedInventory = queriedInventory;
        this.scenarioType = AgentScopeScenarioType.INVENTORY;
    }
}
