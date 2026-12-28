package com.item.platform.multiagent.agentscope.repository;

import com.item.platform.multiagent.agentscope.entity.AgentScopePurchaseDraftEntity;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Repository;

/**
 * 内存采购草稿仓储。
 */
@Repository
public class AgentScopePurchaseDraftRepository {
    private final AtomicInteger sequence = new AtomicInteger(1);
    private final Map<String, AgentScopePurchaseDraftEntity> drafts = new ConcurrentHashMap<>();

    /**
     * 创建并保存采购申请草稿。
     */
    public AgentScopePurchaseDraftEntity create(String warehouseName, String productName,
                                                int targetQuantity, int purchaseQuantity, String reason) {
        String draftId = "PD-" + sequence.getAndIncrement();
        AgentScopePurchaseDraftEntity entity = new AgentScopePurchaseDraftEntity(
                draftId, warehouseName, productName, targetQuantity, purchaseQuantity, reason);
        drafts.put(draftId, entity);
        return entity;
    }

    /**
     * 按草稿编号查询采购草稿。
     */
    public Optional<AgentScopePurchaseDraftEntity> findById(String draftId) {
        return Optional.ofNullable(drafts.get(draftId));
    }
}
