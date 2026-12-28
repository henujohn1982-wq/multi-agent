package com.item.platform.multiagent.agentscope.service;

import com.item.platform.multiagent.agentscope.entity.AgentScopeScenarioType;
import com.item.platform.multiagent.agentscope.entity.AgentScopeTaskAction;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * 解析用户输入，提取订单或库存场景意图。
 */
@Service
public class AgentScopeTaskIntentParserService {
    private static final Pattern ORDER_ID_PATTERN = Pattern.compile("订单\\s*(\\d{4,})");
    private static final Pattern WAREHOUSE_PATTERN = Pattern.compile("(?:查询|查一下|看下|帮我查询)?\\s*([\\p{IsHan}A-Za-z0-9_-]+)仓库");
    private static final Pattern PRODUCT_PATTERN = Pattern.compile("仓库\\s*([\\p{IsHan}A-Za-z0-9 _-]+?)\\s*的库存");
    private static final Pattern THRESHOLD_PATTERN = Pattern.compile("(?:不足|低于|少于)\\s*(\\d+)\\s*台");
    private static final Pattern SHIPPING_ADDRESS_PATTERN = Pattern.compile(
            "(?:收货地址|地址)(?:修改为|改为|改成|更新为|改到)\\s*([\\p{IsHan}A-Za-z0-9#\\s-]{4,})");

    /**
     * 解析任务意图。
     */
    public AgentScopeTaskIntentRecord parse(String message) {
        if (message.contains("订单")) {
            List<AgentScopeTaskAction> actions = new ArrayList<>();
            actions.add(AgentScopeTaskAction.QUERY_ORDER);
            if (message.contains("取消订单") || message.contains("取消该订单")) {
                actions.add(AgentScopeTaskAction.CANCEL_ORDER);
            }
            if (message.contains("退款")) {
                actions.add(AgentScopeTaskAction.REQUEST_REFUND);
            }
            String shippingAddress = capture(SHIPPING_ADDRESS_PATTERN, message);
            if (shippingAddress != null) {
                actions.add(AgentScopeTaskAction.UPDATE_SHIPPING_ADDRESS);
            }
            return new AgentScopeTaskIntentRecord(
                    AgentScopeScenarioType.ORDER,
                    capture(ORDER_ID_PATTERN, message),
                    null,
                    null,
                    null,
                    shippingAddress,
                    actions);
        }
        if (message.contains("库存")) {
            List<AgentScopeTaskAction> actions = new ArrayList<>();
            actions.add(AgentScopeTaskAction.QUERY_INVENTORY);
            if (message.contains("采购申请") || message.contains("采购草稿") || message.contains("补货")) {
                actions.add(AgentScopeTaskAction.CREATE_PURCHASE_DRAFT);
            }
            return new AgentScopeTaskIntentRecord(
                    AgentScopeScenarioType.INVENTORY,
                    null,
                    capture(WAREHOUSE_PATTERN, message),
                    capture(PRODUCT_PATTERN, message),
                    captureInteger(THRESHOLD_PATTERN, message),
                    null,
                    actions);
        }
        return new AgentScopeTaskIntentRecord(null, null, null, null, null, null, List.of());
    }

    private String capture(Pattern pattern, String message) {
        Matcher matcher = pattern.matcher(message);
        return matcher.find() ? matcher.group(1).strip().replaceAll("[，。；;,.]+$", "") : null;
    }

    private Integer captureInteger(Pattern pattern, String message) {
        String captured = capture(pattern, message);
        return captured == null ? null : Integer.parseInt(captured);
    }
}
