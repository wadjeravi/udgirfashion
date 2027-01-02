package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.entity.ProductAudit;
import com.texity.udgirfashion.catalog.entity.ProductAudit.ChangeType;
import com.texity.udgirfashion.catalog.entity.ProductAudit.EntityType;
import com.texity.udgirfashion.catalog.repository.ProductAuditRepository;
import com.texity.udgirfashion.common.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/** Writes product_audit rows: who changed what, with the old and new values. */
@Service
public class ProductAuditService {

    private final ProductAuditRepository audits;

    public ProductAuditService(ProductAuditRepository audits) {
        this.audits = audits;
    }

    @Transactional
    public void record(long productId, EntityType type, long entityId, ChangeType change,
                       Map<String, ?> oldValues, Map<String, ?> newValues, CurrentUser actor) {
        ProductAudit a = new ProductAudit();
        a.setProductId(productId);
        a.setEntityType(type);
        a.setEntityId(entityId);
        a.setChangeType(change);
        a.setOldValues(oldValues == null ? null : new LinkedHashMap<>(oldValues));
        a.setNewValues(newValues == null ? null : new LinkedHashMap<>(newValues));
        a.setChangedBy(actor.userId());
        a.setActorRole(actor.role());
        audits.save(a);
    }
}
