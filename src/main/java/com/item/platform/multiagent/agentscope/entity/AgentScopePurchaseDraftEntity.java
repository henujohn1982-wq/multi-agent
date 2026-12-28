package com.item.platform.multiagent.agentscope.entity;

/**
 * 采购申请草稿实体。
 *
 * @param draftId          草稿编号
 * @param warehouseName    仓库名称
 * @param productName      商品名称
 * @param targetQuantity   目标库存
 * @param purchaseQuantity 建议采购数量
 * @param reason           申请原因
 */
public record AgentScopePurchaseDraftEntity(
        String draftId,
        String warehouseName,
        String productName,
        int targetQuantity,
        int purchaseQuantity,
        String reason) {
}
