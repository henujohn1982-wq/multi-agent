package com.item.platform.multiagent.agentscope.controller;

import com.item.platform.multiagent.agentscope.service.AgentScopeOrderService;
import com.item.platform.multiagent.request.AgentRequestRecord;
import com.item.platform.multiagent.response.AgentResponseRecord;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AgentScope 业务自动执行接口。
 */
@RestController
@RequestMapping("/api/agentscope")
public class AgentScopeController {
    private final AgentScopeOrderService agentScopeOrderService;

    public AgentScopeController(AgentScopeOrderService agentScopeOrderService) {
        this.agentScopeOrderService = agentScopeOrderService;
    }

    /**
     * 订单处理示例入口。
     */
    @PostMapping("/order")
    AgentResponseRecord order(@RequestBody AgentRequestRecord request) {
        return agentScopeOrderService.executeOrderWorkflow(request.checkedMessage());
    }

    /**
     * 通用任务入口，可覆盖库存等其他场景。
     */
    @PostMapping("/task")
    AgentResponseRecord task(@RequestBody AgentRequestRecord request) {
        return agentScopeOrderService.executeTaskWorkflow(request.checkedMessage());
    }
}
