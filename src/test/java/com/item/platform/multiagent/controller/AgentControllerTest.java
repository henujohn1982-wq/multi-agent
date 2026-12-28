package com.item.platform.multiagent.controller;

import com.item.platform.multiagent.service.GoogleReviewService;
import com.item.platform.multiagent.service.OpenAiSupportService;
import com.item.platform.multiagent.service.AgentWorkflowRunner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"agents.openai.live=false", "agents.google.live=false"})
@AutoConfigureMockMvc
class AgentControllerTest {
    @Autowired MockMvc mvc;
    @Autowired
    AgentWorkflowRunner workflowRunner;

    private ResultActions send(String route, String message) throws Exception {
        return mvc.perform(post("/api/" + route).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"" + message + "\"}"));
    }

    @Test
    void routesBillingAndTechnicalMessagesInJava() throws Exception {
        send("openai/support", "重复扣款了，如何退款？").andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("demo"))
                .andExpect(jsonPath("$.agents", contains("triage", "billing")))
                .andExpect(jsonPath("$.answer", containsString("扣款")));
        send("openai/support", "升级后无法登录").andExpect(status().isOk())
                .andExpect(jsonPath("$.agents", contains("triage", "technical")))
                .andExpect(jsonPath("$.answer", containsString("客户端")));
    }

    @Test
    void editorSeesBothParallelOutputsAndEachRequestHasItsOwnSession() throws Exception {
        send("google/review", "支持按日期导出订单").andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("demo"))
                .andExpect(jsonPath("$.agents", containsInAnyOrder("product", "engineering", "editor")))
                .andExpect(jsonPath("$.agents[2]").value("editor"))
                .andExpect(jsonPath("$.answer", containsString("筛选条件")))
                .andExpect(jsonPath("$.answer", containsString("跨账号")))
                .andExpect(jsonPath("$.answer", not(containsString("You are an agent"))));
        send("google/review", "增加新建订单功能").andExpect(status().isOk())
                .andExpect(jsonPath("$.answer", containsString("幂等")))
                .andExpect(jsonPath("$.answer", not(containsString("导出"))));
    }

    @Test
    void executesAgentScopeOrderScenario() throws Exception {
        send("agentscope/order", "帮我查询订单 10086，如果还没有发货就取消订单，并申请退款。")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("demo"))
                .andExpect(jsonPath("$.agents", contains("coordinator", "order_query", "order_cancel", "refund")))
                .andExpect(jsonPath("$.answer", containsString("订单 10086")))
                .andExpect(jsonPath("$.answer", containsString("取消订单")))
                .andExpect(jsonPath("$.answer", containsString("退款申请")));
    }

    @Test
    void executesGenericAgentScopeInventoryScenario() throws Exception {
        send("agentscope/task", "帮我查询上海仓库 iPhone 17 的库存，如果不足 100 台，就生成采购申请草稿")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("demo"))
                .andExpect(jsonPath("$.agents", contains("coordinator", "inventory_query", "purchase_draft")))
                .andExpect(jsonPath("$.answer", containsString("上海仓库")))
                .andExpect(jsonPath("$.answer", containsString("采购申请草稿")));
    }

    @Test
    void invalidMessagesAreRejectedBeforeRunningAgents() throws Exception {
        send("google/review", "  ").andExpect(status().isBadRequest());
        send("openai/support", "x".repeat(2001)).andExpect(status().isBadRequest());
        send("agentscope/order", "请帮我取消未发货订单").andExpect(status().isBadRequest());
    }

    @Test
    void missingLiveKeysNeverFallBackToDemo() {
        var google = new GoogleReviewService(true, "unused", "");
        var openai = new OpenAiSupportService(workflowRunner, true, "unused", "");
        assertThatThrownBy(() -> google.executeReviewWorkflow("test")).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("GOOGLE_API_KEY");
        assertThatThrownBy(() -> openai.executeSupportWorkflow("test")).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("OPENAI_API_KEY");
    }

    @Test
    void exposesModesForAllExamples() throws Exception {
        mvc.perform(post("/api/openai/support").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"重复扣款\"}"));
        mvc.perform(post("/api/google/review").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"导出订单\"}"));
        mvc.perform(post("/api/agentscope/order").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"帮我查询订单 10086，如果还没有发货就取消订单，并申请退款。\"}"));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/modes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.['openai/support']").value(false))
                .andExpect(jsonPath("$.['google/review']").value(false))
                .andExpect(jsonPath("$.['agentscope/order']").value(false))
                .andExpect(jsonPath("$.['agentscope/task']").value(false));
    }
}
