package com.shopnexus.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Public API of the order module (used by the admin dashboard). */
public interface OrderApi {

    OrderStats stats(int days);

    record OrderStats(long totalOrders, BigDecimal revenue, Map<OrderStatus, Long> byStatus, List<DailyRevenue> daily) {
    }

    record DailyRevenue(LocalDate day, long orders, BigDecimal revenue) {
    }
}
