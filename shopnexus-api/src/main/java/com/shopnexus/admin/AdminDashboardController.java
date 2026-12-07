package com.shopnexus.admin;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.catalog.CatalogApi;
import com.shopnexus.identity.IdentityApi;
import com.shopnexus.inventory.InventoryApi;
import com.shopnexus.inventory.InventoryApi.StockLevel;
import com.shopnexus.invoice.InvoiceApi;
import com.shopnexus.notification.NotificationApi;
import com.shopnexus.order.OrderApi;
import com.shopnexus.order.OrderApi.OrderStats;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/admin/dashboard")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin · Dashboard")
class AdminDashboardController {

    private final OrderApi orders;
    private final IdentityApi identity;
    private final CatalogApi catalog;
    private final InventoryApi inventory;
    private final InvoiceApi invoices;
    private final NotificationApi notifications;

    AdminDashboardController(OrderApi orders, IdentityApi identity, CatalogApi catalog, InventoryApi inventory,
            InvoiceApi invoices, NotificationApi notifications) {
        this.orders = orders;
        this.identity = identity;
        this.catalog = catalog;
        this.inventory = inventory;
        this.invoices = invoices;
        this.notifications = notifications;
    }

    record Dashboard(OrderStats orders, long users, long activeProducts, long invoicesIssued, long failedNotifications,
            List<StockLevel> lowStock) {
    }

    @GetMapping
    Dashboard dashboard(@RequestParam(defaultValue = "14") int days) {
        return new Dashboard(orders.stats(Math.min(Math.max(days, 1), 90)), identity.countUsers(),
                catalog.countActiveProducts(), invoices.countIssued(), notifications.countFailed(),
                inventory.lowStock(10));
    }
}
