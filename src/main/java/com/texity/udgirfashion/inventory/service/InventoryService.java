package com.texity.udgirfashion.inventory.service;

import com.texity.udgirfashion.catalog.repository.ProductVariantRepository;
import com.texity.udgirfashion.catalog.service.ListingRefresher;
import com.texity.udgirfashion.common.api.ErrorDetail;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.inventory.entity.ReservationStatus;
import com.texity.udgirfashion.inventory.entity.StockReservation;
import com.texity.udgirfashion.inventory.repository.StockReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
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

    private final ProductVariantRepository variants;
    private final StockReservationRepository reservations;
    private final ListingRefresher listings;

    public InventoryService(ProductVariantRepository variants, StockReservationRepository reservations, ListingRefresher listings) {
        this.variants = variants;
        this.reservations = reservations;
        this.listings = listings;
    }

    /**
     * Merchant sets the physical stock. Refused with STOCK_BELOW_RESERVED if it would go under the quantity
     * held for unpaid orders. Returns the stock before the change.
     */
    @Transactional
    public int setStock(long variantId, int newStock, long actorId) {
        int before = variants.findStockQty(variantId).orElseThrow(() -> BusinessException.notFound("Variant"));
        if (variants.setStock(variantId, newStock, actorId) == 0) {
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
        Instant expiresAt = Instant.now().plus(holdFor);
        for (var e : sorted.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) {
                throw BusinessException.invalid("qty", "INVALID_VALUE", "Quantity must be at least 1");
            }
            if (variants.hold(e.getKey(), e.getValue()) == 0) {
                throw new BusinessException(ErrorCode.OUT_OF_STOCK, null,
                        List.of(ErrorDetail.of("variantId", "OUT_OF_STOCK", "Variant " + e.getKey() + " doesn't have enough stock")));
            }
            StockReservation hold = new StockReservation();
            hold.setOrderId(orderId);
            hold.setVariantId(e.getKey());
            hold.setQty(e.getValue());
            hold.setStatus(ReservationStatus.ACTIVE);
            hold.setExpiresAt(expiresAt);
            reservations.save(hold);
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
        return finish(orderId, ReservationStatus.CONSUMED);
    }

    /** Hold expired or the unpaid order was cancelled: stock becomes available again. Safe to call twice. */
    @Transactional
    public int release(long orderId) {
        return finish(orderId, ReservationStatus.RELEASED);
    }

    /** Releases every hold past its expiry. Returns the orders that lost their hold, for the expiry job to cancel. */
    @Transactional
    public List<Long> releaseExpired() {
        List<Long> orders = reservations.findOrderIdsWithExpiredHolds(Instant.now());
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
        if (variants.addStock(variantId, qty, actorId) == 0) {
            throw BusinessException.notFound("Variant");
        }
        listings.refreshForVariants(List.of(variantId));
    }

    /**
     * Locks the order's ACTIVE holds (so a racing consume and release can't both win), gives them their final
     * status, then adjusts each variant in ascending id order.
     */
    private int finish(long orderId, ReservationStatus status) {
        List<StockReservation> holds = reservations.lockActiveByOrderId(orderId);
        for (StockReservation hold : holds) {
            hold.setStatus(status);
            if (status == ReservationStatus.CONSUMED) {
                variants.sellHeld(hold.getVariantId(), hold.getQty());
            } else {
                variants.releaseHeld(hold.getVariantId(), hold.getQty());
            }
        }
        listings.refreshForVariants(holds.stream().map(StockReservation::getVariantId).toList());
        return holds.size();
    }
}
