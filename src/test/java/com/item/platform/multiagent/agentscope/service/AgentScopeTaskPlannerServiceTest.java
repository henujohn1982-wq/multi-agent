package com.item.platform.multiagent.agentscope.service;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AgentScopeTaskPlannerServiceTest {

    private final AgentScopeTaskPlannerService plannerService =
            new AgentScopeTaskPlannerService(new AgentScopeTaskIntentParserService());

    @Test
    @SuppressWarnings("unchecked")
    void buildPlanSchemaShouldRequireAllTopLevelProperties() {
        Map<String, Object> schema = plannerService.buildPlanSchema();
        Map<String, Object> properties = (Map<String, Object>) schema.get("properties");
        List<String> required = (List<String>) schema.get("required");

        assertThat(required).containsExactlyElementsOf(properties.keySet());
    }
}
