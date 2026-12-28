package com.texity.udgirfashion.inventory;

import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.inventory.service.InventoryService;
import com.texity.udgirfashion.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Test cases INV-16 to INV-37 at the service level. The order and payment APIs don't exist yet, so these
 * call InventoryService the way checkout, the Razorpay webhook and the expiry job will.
 */
class StockReservationIT extends IntegrationTest {

    private static final Duration HOLD = Duration.ofMinutes(15);

    @Autowired
    InventoryService inventory;
    @Autowired
    TransactionTemplate tx;

    private record Stock(int stock, int reserved) {
    }

    private Stock stockOf(long variantId) {
        return jdbc.sql("SELECT stock_qty, reserved_qty FROM product_variant WHERE id = :id").param("id", variantId)
                .query((rs, n) -> new Stock(rs.getInt(1), rs.getInt(2))).single();
    }

    private String reservationStatus(long orderId) {
        return jdbc.sql("SELECT string_agg(DISTINCT status, ',') FROM stock_reservation WHERE order_id = :o")
                .param("o", orderId).query(String.class).single();
    }

    private void reserve(long orderId, Map<Long, Integer> lines) {
        tx.executeWithoutResult(s -> inventory.reserve(orderId, lines, HOLD));
    }

    @Test
    @DisplayName("INV-16 order placed: 2 held for 15 minutes")
    void inv16() throws Exception {
        publishedKurta();
        long v = variantId("KRT-RED-M");
        long order = createOrder();
        reserve(order, Map.of(v, 2));
        assertThat(stockOf(v)).isEqualTo(new Stock(10, 2));
        assertThat(reservationStatus(order)).isEqualTo("ACTIVE");
        long minutes = jdbc.sql("SELECT round(extract(epoch FROM expires_at - now()) / 60) FROM stock_reservation WHERE order_id = :o")
                .param("o", order).query(Long.class).single();
        assertThat(minutes).isEqualTo(15);
    }

    @Test
    @DisplayName("INV-17 and INV-32 payment succeeds: held stock is sold, and a repeated webhook changes nothing")
    void inv17inv32() throws Exception {
        publishedKurta();
        long v = variantId("KRT-RED-M");
        long order = createOrder();
        reserve(order, Map.of(v, 2));
        assertThat(inventory.consume(order)).isEqualTo(1);
        assertThat(inventory.consume(order)).isZero();
        assertThat(inventory.consume(order)).isZero();
        assertThat(stockOf(v)).isEqualTo(new Stock(8, 0));
        assertThat(reservationStatus(order)).isEqualTo("CONSUMED");
    }

    @Test
    @DisplayName("INV-18 and INV-37 not paid in time: released once even if the job runs twice")
    void inv18inv37() throws Exception {
        publishedKurta();
        long v = variantId("KRT-RED-M");
        long order = createOrder();
        reserve(order, Map.of(v, 2));
        jdbc.sql("UPDATE stock_reservation SET expires_at = now() - interval '1 minute'").update();
        assertThat(inventory.releaseExpired()).containsExactly(order);
        assertThat(inventory.releaseExpired()).isEmpty();
        assertThat(stockOf(v)).isEqualTo(new Stock(10, 0));
        assertThat(reservationStatus(order)).isEqualTo("RELEASED");
    }

    @Test
    @DisplayName("INV-21 and INV-22 not enough stock: nothing is held, even for the items that had stock")
    void inv21inv22() throws Exception {
        publishedKurta();
        long m = variantId("KRT-RED-M");
        long l = variantId("KRT-RED-L");
        long order = createOrder();
        assertThatThrownBy(() -> reserve(order, Map.of(m, 11)))
                .isInstanceOf(BusinessException.class).extracting(e -> ((BusinessException) e).code()).isEqualTo(ErrorCode.OUT_OF_STOCK);
        Map<Long, Integer> twoItems = new LinkedHashMap<>();
        twoItems.put(m, 2);
        twoItems.put(l, 6);
        assertThatThrownBy(() -> reserve(order, twoItems)).isInstanceOf(BusinessException.class);
        assertThat(stockOf(m)).isEqualTo(new Stock(10, 0));
        assertThat(stockOf(l)).isEqualTo(new Stock(5, 0));
        assertThat(jdbc.sql("SELECT count(*) FROM stock_reservation").query(Long.class).single()).isZero();
    }

    @Test
    @DisplayName("Inactive variant can't be held")
    void inactiveVariant() throws Exception {
        publishedKurta();
        long m = variantId("KRT-RED-M");
        jdbc.sql("UPDATE product_variant SET is_active = false WHERE id = :id").param("id", m).update();
        long order = createOrder();
        assertThatThrownBy(() -> reserve(order, Map.of(m, 1))).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("INV-23, INV-25, INV-26 stock added back after it was sold")
    void inv23inv25inv26() throws Exception {
        publishedKurta();
        long v = variantId("KRT-RED-M");
        long order = createOrder();
        reserve(order, Map.of(v, 2));
        inventory.consume(order);
        inventory.addBack(v, 2, USER_A);
        assertThat(stockOf(v)).isEqualTo(new Stock(10, 0));
    }

    @Test
    @DisplayName("Holding the last pieces marks the product out of stock; releasing brings it back")
    void listingFollowsHolds() throws Exception {
        long product = publishedKurta();
        long m = variantId("KRT-RED-M");
        long l = variantId("KRT-RED-L");
        long order = createOrder();
        reserve(order, Map.of(m, 10, l, 5));
        assertThat(jdbc.sql("SELECT in_stock FROM product WHERE id = :id").param("id", product).query(Boolean.class).single()).isFalse();
        inventory.release(order);
        assertThat(jdbc.sql("SELECT in_stock FROM product WHERE id = :id").param("id", product).query(Boolean.class).single()).isTrue();
    }

    @Test
    @DisplayName("INV-29 and INV-30 100 customers buy 1 each with 10 in stock: exactly 10 succeed")
    void inv29inv30() throws Exception {
        publishedKurta();
        long v = variantId("KRT-RED-M");
        List<Long> orders = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            orders.add(createOrder());
        }
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger outOfStock = new AtomicInteger();
        runTogether(orders.stream().<Callable<Void>>map(order -> () -> {
            try {
                reserve(order, Map.of(v, 1));
                ok.incrementAndGet();
            } catch (BusinessException e) {
                if (e.code() == ErrorCode.OUT_OF_STOCK) {
                    outOfStock.incrementAndGet();
                }
            }
            return null;
        }).toList());
        assertThat(ok.get()).isEqualTo(10);
        assertThat(outOfStock.get()).isEqualTo(90);
        assertThat(stockOf(v)).isEqualTo(new Stock(10, 10));
    }

    @Test
    @DisplayName("INV-31 orders with the same two items in opposite order never deadlock")
    void inv31() throws Exception {
        publishedKurta();
        long m = variantId("KRT-RED-M");
        long l = variantId("KRT-RED-L");
        jdbc.sql("UPDATE product_variant SET stock_qty = 1000").update();
        List<Callable<Void>> tasks = new ArrayList<>();
        AtomicInteger failures = new AtomicInteger();
        for (int i = 0; i < 60; i++) {
            long order = createOrder();
            Map<Long, Integer> lines = new LinkedHashMap<>();
            if (i % 2 == 0) {
                lines.put(m, 1);
                lines.put(l, 1);
            } else {
                lines.put(l, 1);
                lines.put(m, 1);
            }
            tasks.add(() -> {
                try {
                    reserve(order, lines);
                } catch (RuntimeException e) {
                    failures.incrementAndGet();
                }
                return null;
            });
        }
        runTogether(tasks);
        assertThat(failures.get()).isZero();
        assertThat(stockOf(m).reserved()).isEqualTo(60);
        assertThat(stockOf(l).reserved()).isEqualTo(60);
    }

    @Test
    @DisplayName("INV-33 and INV-35 payment and expiry at the same moment: exactly one wins")
    void inv33inv35() throws Exception {
        publishedKurta();
        long v = variantId("KRT-RED-M");
        jdbc.sql("UPDATE product_variant SET stock_qty = 100 WHERE id = :id").param("id", v).update();
        for (int round = 0; round < 20; round++) {
            long order = createOrder();
            reserve(order, Map.of(v, 1));
            AtomicInteger consumed = new AtomicInteger();
            AtomicInteger released = new AtomicInteger();
            runTogether(List.of(
                    () -> { consumed.addAndGet(inventory.consume(order)); return null; },
                    () -> { consumed.addAndGet(inventory.consume(order)); return null; },
                    () -> { released.addAndGet(inventory.release(order)); return null; }));
            assertThat(consumed.get() + released.get()).as("round %d", round).isEqualTo(1);
        }
        Stock s = stockOf(v);
        assertThat(s.reserved()).isZero();
        long sold = jdbc.sql("SELECT count(*) FROM stock_reservation WHERE status = 'CONSUMED'").query(Long.class).single();
        assertThat(s.stock()).isEqualTo(100 - sold);
    }

    private static void runTogether(List<Callable<Void>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(tasks.size(), 32));
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Void>> futures = new ArrayList<>();
            for (Callable<Void> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            for (Future<Void> f : futures) {
                f.get();
            }
        } finally {
            pool.shutdown();
        }
    }
}
