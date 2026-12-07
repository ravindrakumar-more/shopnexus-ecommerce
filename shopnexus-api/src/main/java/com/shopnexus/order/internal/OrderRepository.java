package com.shopnexus.order.internal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.shopnexus.order.OrderStatus;

interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByOrderNumber(String orderNumber);

    @EntityGraph(attributePaths = "items")
    Page<Order> findByUserIdOrderByPlacedAtDesc(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "items")
    @Query("""
            select o from Order o
            where (:status is null or o.status = :status)
              and (:q is null or lower(o.orderNumber) like lower(concat('%', cast(:q as string), '%'))
                   or lower(o.customerEmail) like lower(concat('%', cast(:q as string), '%')))
            order by o.placedAt desc
            """)
    Page<Order> adminSearch(OrderStatus status, String q, Pageable pageable);

    @Query("select o.id from Order o where o.status = com.shopnexus.order.OrderStatus.PENDING_PAYMENT and o.placedAt < :before")
    List<Long> findUnpaidBefore(Instant before);

    @Query("select o.status as status, count(o) as count from Order o group by o.status")
    List<StatusCount> countByStatus();

    interface StatusCount {
        OrderStatus getStatus();

        long getCount();
    }

    @Query(value = """
            select cast(date_trunc('day', placed_at) as date) as day, count(*) as orders, coalesce(sum(total), 0) as revenue
              from ordering.orders
             where placed_at >= :since and status in ('CONFIRMED', 'PACKED', 'SHIPPED', 'DELIVERED')
             group by 1 order by 1
            """, nativeQuery = true)
    List<Object[]> dailyRevenue(Instant since);

    @Query("select coalesce(sum(o.total), 0) from Order o where o.status in :statuses")
    java.math.BigDecimal revenue(java.util.Collection<OrderStatus> statuses);
}
