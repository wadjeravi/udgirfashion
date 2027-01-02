package com.texity.udgirfashion.inventory.repository;

import com.texity.udgirfashion.inventory.entity.StockReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {

    /**
     * Locks the order's ACTIVE holds. A second caller waits here, then finds none left, so payment and
     * expiry can't both win.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from StockReservation r where r.orderId = :orderId and r.status = ACTIVE order by r.variantId")
    List<StockReservation> lockActiveByOrderId(@Param("orderId") Long orderId);

    @Query("select distinct r.orderId from StockReservation r where r.status = ACTIVE and r.expiresAt < :now order by r.orderId")
    List<Long> findOrderIdsWithExpiredHolds(@Param("now") Instant now);
}
