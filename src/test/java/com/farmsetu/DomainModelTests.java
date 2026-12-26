package com.farmsetu;

import com.farmsetu.entity.*;
import com.farmsetu.entity.enums.*;
import com.farmsetu.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that the JPA mappings load, the constraints work, and stock reservation cannot oversell.
 * Runs on in-memory H2 (MySQL mode), not on a real MySQL server.
 */
@SpringBootTest
class DomainModelTests {

    @Autowired UserRepository users;
    @Autowired AddressRepository addresses;
    @Autowired ProductCategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired CartRepository carts;
    @Autowired OrderRepository orders;
    @Autowired ReviewRepository reviews;
    @Autowired TransactionTemplate tx;

    private static int counter = 0;

    private synchronized String uniq() {
        return String.valueOf(++counter) + System.nanoTime();
    }

    private User newUser(Role role) {
        String u = uniq();
        User user = new User();
        user.setFullName("Test " + role);
        user.setMobile(u.substring(0, Math.min(15, u.length())));
        user.setPasswordHash("$2a$10$hashplaceholderhashplaceholderhashplaceholderhashplacehold");
        user.setRole(role);
        return users.save(user);
    }

    private Address newAddress(User owner) {
        Address a = new Address();
        a.setUser(owner);
        a.setState("Andhra Pradesh");
        a.setDistrict("Bapatla");
        a.setPinCode("523157");
        return addresses.save(a);
    }

    private Product newProduct(User farmer, String stock, LocalDate expiry) {
        Product p = new Product();
        p.setFarmer(farmer);
        p.setCategory(categories.findByName("Vegetables").orElseThrow());
        p.setAddress(newAddress(farmer));
        p.setName("Tomato");
        p.setAvailableQuantity(new BigDecimal(stock));
        p.setUnit(Unit.KG);
        p.setPricePerUnit(new BigDecimal("30.00"));
        p.setHarvestDate(LocalDate.now().minusDays(1));
        p.setExpiryDate(expiry);
        return products.save(p);
    }

    @Test
    void contextLoadsAndCategoriesAreSeeded() {
        assertEquals(7, categories.count());
        assertEquals(3, categories.findByName("Leafy Vegetables").orElseThrow().getDefaultShelfLifeDays());
    }

    @Test
    void duplicateMobileIsRejected() {
        User first = newUser(Role.BUYER);
        User dup = new User();
        dup.setFullName("Dup");
        dup.setMobile(first.getMobile());
        dup.setPasswordHash("x");
        dup.setRole(Role.BUYER);
        assertThrows(DataIntegrityViolationException.class, () -> users.saveAndFlush(dup));
    }

    @Test
    void negativeStockIsRejectedByDatabase() {
        User farmer = newUser(Role.FARMER);
        Product p = newProduct(farmer, "10.000", LocalDate.now().plusDays(5));
        p.setAvailableQuantity(new BigDecimal("-1"));
        assertThrows(DataIntegrityViolationException.class, () -> products.saveAndFlush(p));
    }

    @Test
    void fullOrderGraphPersistsAndDuplicateReviewIsRejected() {
        User farmer = newUser(Role.FARMER);
        User buyer = newUser(Role.BUYER);
        Product product = newProduct(farmer, "100.000", LocalDate.now().plusDays(5));

        Long orderId = tx.execute(status -> {
            Order order = new Order();
            order.setOrderNumber("FS-TEST-" + uniq());
            order.setBuyer(buyer);
            order.setFarmer(farmer);
            order.setDeliveryType(DeliveryType.BUYER_PICKUP);
            order.setTotalAmount(new BigDecimal("300.00"));

            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProduct(product);
            item.setProductName(product.getName());
            item.setUnit(Unit.KG);
            item.setQuantity(new BigDecimal("10"));
            item.setUnitPrice(new BigDecimal("30.00"));
            item.setLineTotal(new BigDecimal("300.00"));
            order.getItems().add(item);

            Payment payment = new Payment();
            payment.setOrder(order);
            payment.setAmount(order.getTotalAmount());
            order.setPayment(payment);

            return orders.save(order).getId();
        });

        Order saved = tx.execute(s -> {
            Order o = orders.findById(orderId).orElseThrow();
            o.getItems().size();
            o.getPayment().getStatus();
            return o;
        });
        assertEquals(OrderStatus.PENDING, saved.getStatus());
        assertEquals(1, saved.getItems().size());
        assertEquals(PaymentMethod.COD, saved.getPayment().getMethod());
        assertEquals(PaymentStatus.PENDING, saved.getPayment().getStatus());
        // ownership-safe lookups
        assertTrue(orders.findByIdAndBuyerId(orderId, buyer.getId()).isPresent());
        assertTrue(orders.findByIdAndBuyerId(orderId, farmer.getId()).isEmpty());

        OrderItem item = saved.getItems().get(0);
        Review r1 = review(item, buyer, farmer, product, 5);
        reviews.saveAndFlush(r1);
        Review r2 = review(item, buyer, farmer, product, 4);
        assertThrows(DataIntegrityViolationException.class, () -> reviews.saveAndFlush(r2),
                "a second review for the same purchase must be rejected");
        assertEquals(5.0, reviews.averageRatingForFarmer(farmer.getId()));
    }

    private Review review(OrderItem item, User buyer, User farmer, Product product, int rating) {
        Review r = new Review();
        r.setOrderItem(item);
        r.setBuyer(buyer);
        r.setFarmer(farmer);
        r.setProduct(product);
        r.setRating(rating);
        return r;
    }

    @Test
    void ratingOutsideOneToFiveIsRejected() {
        User farmer = newUser(Role.FARMER);
        User buyer = newUser(Role.BUYER);
        Product product = newProduct(farmer, "10.000", LocalDate.now().plusDays(5));
        Long orderId = tx.execute(s -> {
            Order order = new Order();
            order.setOrderNumber("FS-TEST-" + uniq());
            order.setBuyer(buyer);
            order.setFarmer(farmer);
            order.setDeliveryType(DeliveryType.BUYER_PICKUP);
            order.setTotalAmount(new BigDecimal("30.00"));
            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProduct(product);
            item.setProductName("Tomato");
            item.setUnit(Unit.KG);
            item.setQuantity(BigDecimal.ONE);
            item.setUnitPrice(new BigDecimal("30.00"));
            item.setLineTotal(new BigDecimal("30.00"));
            order.getItems().add(item);
            return orders.save(order).getId();
        });
        OrderItem item = tx.execute(s -> orders.findById(orderId).orElseThrow().getItems().get(0));
        Review bad = review(item, buyer, farmer, product, 6);
        assertThrows(DataIntegrityViolationException.class, () -> reviews.saveAndFlush(bad));
    }

    @Test
    void reserveStockNeverGoesNegativeAndRestoreWorks() {
        User farmer = newUser(Role.FARMER);
        Product p = newProduct(farmer, "10.000", LocalDate.now().plusDays(5));
        LocalDate today = LocalDate.now();

        assertEquals(1, products.reserveStock(p.getId(), new BigDecimal("6"), today));
        assertEquals(0, products.reserveStock(p.getId(), new BigDecimal("6"), today), "only 4 left");
        assertEquals(0, new BigDecimal("4").compareTo(products.findById(p.getId()).orElseThrow().getAvailableQuantity()));

        assertEquals(1, products.restoreStock(p.getId(), new BigDecimal("6")));
        assertEquals(0, new BigDecimal("10").compareTo(products.findById(p.getId()).orElseThrow().getAvailableQuantity()));
        assertTrue(products.findById(p.getId()).orElseThrow().getVersion() >= 2, "version column is bumped by the bulk updates");
    }

    @Test
    void expiredOrUnavailableProductsCannotBeReserved() {
        User farmer = newUser(Role.FARMER);
        LocalDate today = LocalDate.now();

        Product expired = newProduct(farmer, "10.000", today.minusDays(1));
        assertEquals(0, products.reserveStock(expired.getId(), BigDecimal.ONE, today));

        Product switchedOff = newProduct(farmer, "10.000", today.plusDays(5));
        switchedOff.setStatus(ProductStatus.UNAVAILABLE);
        products.saveAndFlush(switchedOff);
        assertEquals(0, products.reserveStock(switchedOff.getId(), BigDecimal.ONE, today));
    }

    @Test
    void simultaneousBuyersCannotOversell() throws Exception {
        User farmer = newUser(Role.FARMER);
        Product p = newProduct(farmer, "10.000", LocalDate.now().plusDays(5));
        int buyers = 25;

        ExecutorService pool = Executors.newFixedThreadPool(buyers);
        CountDownLatch ready = new CountDownLatch(buyers);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < buyers; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                if (products.reserveStock(p.getId(), BigDecimal.ONE, LocalDate.now()) == 1) {
                    successes.incrementAndGet();
                }
                return null;
            }));
        }
        ready.await();
        go.countDown();
        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(10, successes.get(), "exactly 10 of the 25 simultaneous 1 kg orders may succeed");
        assertEquals(0, BigDecimal.ZERO.compareTo(products.findById(p.getId()).orElseThrow().getAvailableQuantity()));
    }
}
