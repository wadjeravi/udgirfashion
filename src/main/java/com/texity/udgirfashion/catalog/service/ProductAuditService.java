package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.common.security.CurrentUser;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/** Writes product_audit rows: who changed what, with the old and new values. */
@Service
public class ProductAuditService {

    public enum EntityType { PRODUCT, VARIANT }

    public enum ChangeType { CREATE, UPDATE, STATUS, BLOCK, UNBLOCK, STOCK }

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    public ProductAuditService(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional
    public void record(long productId, EntityType type, long entityId, ChangeType change,
                       Map<String, ?> oldValues, Map<String, ?> newValues, CurrentUser actor) {
        jdbc.sql("""
                INSERT INTO product_audit (entity_type, entity_id, product_id, changed_by, actor_role, change_type,
                                           old_values, new_values, created_by, updated_by)
                VALUES (:type, :entityId, :productId, :actor, :role, :change,
                        CAST(:old AS jsonb), CAST(:new AS jsonb), :actor, :actor)
                """)
                .param("type", type.name())
                .param("entityId", entityId)
                .param("productId", productId)
                .param("actor", actor.userId())
                .param("role", actor.role())
                .param("change", change.name())
                .param("old", oldValues == null ? null : json.writeValueAsString(oldValues))
                .param("new", newValues == null ? null : json.writeValueAsString(newValues))
                .update();
    }
}
