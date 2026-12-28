package com.item.platform.multiagent.controller;

import com.item.platform.multiagent.agentscope.service.AgentScopeOrderService;
import com.item.platform.multiagent.request.AgentRequestRecord;
import com.item.platform.multiagent.response.AgentResponseRecord;
import com.item.platform.multiagent.service.GoogleReviewService;
import com.item.platform.multiagent.service.OpenAiSupportService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 提供客服分诊与评审工作流的 HTTP 接口。
 */
@RestController
@RequestMapping("/api")
public class MultiAgentController {
    private final OpenAiSupportService supportService;
    private final GoogleReviewService reviewService;
    private final AgentScopeOrderService agentScopeOrderService;

    /**
     * @param supportService OpenAI 客服工作流服务
     * @param reviewService  Google 评审工作流服务
     * @param agentScopeOrderService AgentScope 通用任务服务
     */
    MultiAgentController(OpenAiSupportService supportService,
                         GoogleReviewService reviewService,
                         AgentScopeOrderService agentScopeOrderService) {
        this.supportService = supportService;
        this.reviewService = reviewService;
        this.agentScopeOrderService = agentScopeOrderService;
    }

    /**
     * 执行 OpenAI 客服分诊流程。
     *
     * @param request 用户请求
     * @return 分诊结果
     */
    @PostMapping("/openai/support")
    AgentResponseRecord support(@RequestBody AgentRequestRecord request) {
        return supportService.executeSupportWorkflow(request.checkedMessage());
    }

    /**
     * 执行 Google ADK 评审流程。
     *
     * @param request 用户请求
     * @return 评审结果
     */
    @PostMapping("/google/review")
    AgentResponseRecord review(@RequestBody AgentRequestRecord request) {
        return reviewService.executeReviewWorkflow(request.checkedMessage());
    }

    /**
     * 返回各示例的运行模式，供前端展示。
     */
    @GetMapping("/modes")
    Map<String, Boolean> modes() {
        return Map.of(
                "openai/support", supportService.isLive(),
                "google/review", reviewService.isLive(),
                "agentscope/order", agentScopeOrderService.isLive(),
                "agentscope/task", agentScopeOrderService.isLive()
        );
    }
}
