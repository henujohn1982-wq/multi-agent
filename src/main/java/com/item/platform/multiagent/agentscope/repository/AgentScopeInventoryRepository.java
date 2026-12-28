package com.item.platform.multiagent.agentscope.repository;

import com.item.platform.multiagent.agentscope.entity.AgentScopeInventoryEntity;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/**
 * 内存库存仓储。
 */
@Repository
public class AgentScopeInventoryRepository {
    private final Map<String, AgentScopeInventoryEntity> inventories = new ConcurrentHashMap<>();

    public AgentScopeInventoryRepository() {
        save(new AgentScopeInventoryEntity("上海", "iPhone 17", 68));
        save(new AgentScopeInventoryEntity("深圳", "iPhone 17", 180));
    }

    /**
     * 查询指定仓库商品库存。
     */
    public Optional<AgentScopeInventoryEntity> findByWarehouseAndProduct(String warehouseName, String productName) {
        return Optional.ofNullable(inventories.get(buildKey(warehouseName, productName)));
    }

    /**
     * 保存库存数据。
     */
    public AgentScopeInventoryEntity save(AgentScopeInventoryEntity inventoryEntity) {
        inventories.put(buildKey(inventoryEntity.warehouseName(), inventoryEntity.productName()), inventoryEntity);
        return inventoryEntity;
    }

    private String buildKey(String warehouseName, String productName) {
        return warehouseName + "::" + productName;
    }
}
