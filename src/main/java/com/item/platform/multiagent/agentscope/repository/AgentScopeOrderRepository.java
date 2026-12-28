package com.item.platform.multiagent.agentscope.repository;

import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderEntity;
import com.item.platform.multiagent.agentscope.entity.AgentScopeOrderStatus;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/**
 * 内存订单仓储。
 */
@Repository
public class AgentScopeOrderRepository {
    private final Map<String, AgentScopeOrderEntity> orders = new ConcurrentHashMap<>();

    public AgentScopeOrderRepository() {
        orders.put("10086", new AgentScopeOrderEntity("10086", "蓝牙耳机",
                new BigDecimal("299.00"), "北京市朝阳区望京街道 8 号", AgentScopeOrderStatus.PENDING_SHIPMENT, false));
        orders.put("10010", new AgentScopeOrderEntity("10010", "机械键盘",
                new BigDecimal("699.00"), "上海市徐汇区虹桥路 66 号", AgentScopeOrderStatus.SHIPPED, false));
    }

    /**
     * 按订单号查询订单。
     */
    public Optional<AgentScopeOrderEntity> findById(String orderId) {
        return Optional.ofNullable(orders.get(orderId));
    }

    /**
     * 保存订单最新状态。
     */
    public AgentScopeOrderEntity save(AgentScopeOrderEntity orderEntity) {
        orders.put(orderEntity.orderId(), orderEntity);
        return orderEntity;
    }
}
