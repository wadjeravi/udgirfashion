package com.texity.udgirfashion.inventory.service;

import com.texity.udgirfashion.catalog.service.ListingRefresher;
import com.texity.udgirfashion.common.api.ErrorDetail;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The only code that changes stock_qty and reserved_qty (design doc LLD §5). Every change is one atomic
 * UPDATE with its condition in the WHERE clause, so two requests can never oversell.
 * Available to sell = stock_qty − reserved_qty.
 */
@Service
public class InventoryService {

    private record Line(long variantId, int qty) {
    }

    private final JdbcClient jdbc;
    private final ListingRefresher listings;

    public InventoryService(JdbcClient jdbc, ListingRefresher listings) {
        this.jdbc = jdbc;
        this.listings = listings;
    }

    /**
     * Merchant sets the physical stock. Refused with STOCK_BELOW_RESERVED if it would go under the quantity
     * held for unpaid orders. Returns the stock before the change.
     */
    @Transactional
    public int setStock(long variantId, int newStock, long actorId) {
        Integer before = jdbc.sql("SELECT stock_qty FROM product_variant WHERE id = :id")
                .param("id", variantId).query(Integer.class).optional()
                .orElseThrow(() -> BusinessException.notFound("Variant"));
        int updated = jdbc.sql("""
                UPDATE product_variant
                   SET stock_qty = :qty, version = version + 1, updated_at = now(), updated_by = :actor
                 WHERE id = :id AND reserved_qty <= :qty
                """).param("qty", newStock).param("actor", actorId).param("id", variantId).update();
        if (updated == 0) {
            throw new BusinessException(ErrorCode.STOCK_BELOW_RESERVED);
        }
        listings.refreshForVariants(List.of(variantId));
        return before;
    }

    /**
     * Holds stock for an order (checkout). Variants are locked in ascending id order so two checkouts can't
     * deadlock. If any variant is short, OUT_OF_STOCK is thrown and the caller's transaction rolls back,
     * so nothing stays held.
     */
    @Transactional
    public void reserve(long orderId, Map<Long, Integer> qtyByVariant, Duration holdFor) {
        TreeMap<Long, Integer> sorted = new TreeMap<>(qtyByVariant);
        for (var e : sorted.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) {
                throw BusinessException.invalid("qty", "INVALID_VALUE", "Quantity must be at least 1");
            }
            int updated = jdbc.sql("""
                    UPDATE product_variant
                       SET reserved_qty = reserved_qty + :qty, version = version + 1, updated_at = now()
                     WHERE id = :id AND is_active AND stock_qty - reserved_qty >= :qty
                    """).param("qty", e.getValue()).param("id", e.getKey()).update();
            if (updated == 0) {
                throw new BusinessException(ErrorCode.OUT_OF_STOCK, null,
                        List.of(ErrorDetail.of("variantId", "OUT_OF_STOCK", "Variant " + e.getKey() + " doesn't have enough stock")));
            }
            jdbc.sql("""
                    INSERT INTO stock_reservation (order_id, variant_id, qty, status, expires_at)
                    VALUES (:order, :variant, :qty, 'ACTIVE', now() + make_interval(secs => :secs))
                    """).param("order", orderId).param("variant", e.getKey()).param("qty", e.getValue())
                    .param("secs", holdFor.toSeconds()).update();
        }
        listings.refreshForVariants(sorted.keySet());
    }

    /**
     * Payment captured (or COD order placed): held stock becomes sold. Safe to call twice: the second call
     * finds nothing ACTIVE and returns 0. Also returns 0 if the hold had already been released, which the
     * order module must treat as a late payment.
     */
    @Transactional
    public int consume(long orderId) {
        return finish(orderId, "CONSUMED", "stock_qty = stock_qty - :qty, reserved_qty = reserved_qty - :qty");
    }

    /** Hold expired or the unpaid order was cancelled: stock becomes available again. Safe to call twice. */
    @Transactional
    public int release(long orderId) {
        return finish(orderId, "RELEASED", "reserved_qty = reserved_qty - :qty");
    }

    /** Releases every hold past its expiry. Returns the orders that lost their hold, for the expiry job to cancel. */
    @Transactional
    public List<Long> releaseExpired() {
        List<Long> orders = jdbc.sql("SELECT DISTINCT order_id FROM stock_reservation WHERE status = 'ACTIVE' AND expires_at < now() ORDER BY order_id")
                .query(Long.class).list();
        List<Long> released = new ArrayList<>();
        for (Long orderId : orders) {
            if (release(orderId) > 0) {
                released.add(orderId);
            }
        }
        return released;
    }

    /** Stock comes back after it was already sold: cancelled after payment, RTO delivered, or a return restocked. */
    @Transactional
    public void addBack(long variantId, int qty, Long actorId) {
        if (qty <= 0) {
            throw BusinessException.invalid("qty", "INVALID_VALUE", "Quantity must be at least 1");
        }
        int updated = jdbc.sql("""
                UPDATE product_variant SET stock_qty = stock_qty + :qty, version = version + 1, updated_at = now(), updated_by = :actor
                 WHERE id = :id
                """).param("qty", qty).param("actor", actorId).param("id", variantId).update();
        if (updated == 0) {
            throw BusinessException.notFound("Variant");
        }
        listings.refreshForVariants(List.of(variantId));
    }

    /**
     * Flips the order's ACTIVE holds to the final status in one statement (so a racing consume and release
     * can't both win), then adjusts each variant in ascending id order.
     */
    private int finish(long orderId, String status, String variantChange) {
        List<Line> lines = jdbc.sql("""
                UPDATE stock_reservation SET status = :status, updated_at = now()
                 WHERE order_id = :order AND status = 'ACTIVE'
                RETURNING variant_id, qty
                """).param("status", status).param("order", orderId)
                .query((rs, n) -> new Line(rs.getLong("variant_id"), rs.getInt("qty"))).list();
        List<Line> sorted = lines.stream().sorted((a, b) -> Long.compare(a.variantId(), b.variantId())).toList();
        for (Line line : sorted) {
            jdbc.sql("UPDATE product_variant SET " + variantChange + ", version = version + 1, updated_at = now() WHERE id = :id")
                    .param("qty", line.qty()).param("id", line.variantId()).update();
        }
        listings.refreshForVariants(sorted.stream().map(Line::variantId).toList());
        return sorted.size();
    }
}
