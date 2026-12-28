package com.item.platform.multiagent.agentscope.entity;

/**
 * 库存实体。
 *
 * @param warehouseName    仓库名称
 * @param productName      商品名称
 * @param availableQuantity 可用库存
 */
public record AgentScopeInventoryEntity(
        String warehouseName,
        String productName,
        int availableQuantity) {
}
