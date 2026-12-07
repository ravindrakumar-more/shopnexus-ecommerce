package com.shopnexus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * End-to-end: browse → cart → checkout (PayNexus simulator) → payment confirmed → order CONFIRMED → invoice PDF →
 * customer cancellation (restock + invoice void) — against real PostgreSQL and Redis containers.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
@ActiveProfiles("local-auth")
class CheckoutFlowIntegrationTest {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() { };

    @LocalServerPort
    int port;

    RestClient http;

    @BeforeEach
    void setUp() {
        http = RestClient.builder().baseUrl("http://localhost:" + port)
                .defaultStatusHandler(HttpStatusCode::isError, (rq, rs) -> {
                    throw new RestClientResponseException(new String(rs.getBody().readAllBytes()), rs.getStatusCode(),
                            "", null, null, null);
                }).build();
    }

    private String token(String email, boolean admin) {
        var res = http.post().uri("/api/dev/token").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "name", "Test User", "admin", admin)).retrieve().body(MAP);
        return "Bearer " + res.get("accessToken");
    }

    @Test
    @SuppressWarnings("unchecked")
    void fullPurchaseAndCancellation() {
        // catalog is public and seeded from Flyway
        var products = http.get().uri("/api/products?category=audio&sort=price-asc").retrieve().body(MAP);
        var items = (List<Map<String, Object>>) products.get("items");
        assertThat(items).isNotEmpty();
        var product = items.getFirst();
        var productId = product.get("id").toString();
        int stockBefore = (Integer) product.get("stock");

        var auth = token("buyer@example.com", false);

        // cart
        http.post().uri("/api/cart/items").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("productId", productId, "qty", 2)).retrieve().body(MAP);
        var cart = http.get().uri("/api/cart").header("Authorization", auth).retrieve().body(MAP);
        assertThat(cart.get("count")).isEqualTo(2);

        // checkout with PayNexus (simulator)
        var checkout = http.post().uri("/api/orders").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("paymentMethod", "PAYNEXUS", "address", Map.of("fullName", "Test User",
                        "phone", "9876543210", "line1", "1 MG Road", "city", "Bengaluru", "state", "Karnataka",
                        "pincode", "560001")))
                .retrieve().body(MAP);
        var order = (Map<String, Object>) checkout.get("order");
        var payment = (Map<String, Object>) checkout.get("payment");
        var orderNumber = order.get("id").toString();
        assertThat(order.get("status")).isEqualTo("pending_payment");

        // stock is reserved immediately
        var reserved = http.get().uri("/api/products/" + productId).retrieve().body(MAP);
        assertThat(reserved.get("stock")).isEqualTo(stockBefore - 2);

        // shopper approves on the PayNexus sheet
        var confirmed = http.post().uri("/api/payments/" + payment.get("paymentId") + "/confirm")
                .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("simulateApproval", true)).retrieve().body(MAP);
        assertThat(confirmed.get("status")).isEqualTo("SUCCEEDED");

        // order confirmed asynchronously, cart emptied, invoice issued
        await().atMost(Duration.ofSeconds(20)).ignoreExceptions().untilAsserted(() -> {
            var o = http.get().uri("/api/orders/" + orderNumber).header("Authorization", auth).retrieve().body(MAP);
            assertThat(o.get("status")).isEqualTo("confirmed");
        });
        await().atMost(Duration.ofSeconds(20)).ignoreExceptions().untilAsserted(() -> {
            var pdf = http.get().uri("/api/invoices/by-order/" + orderNumber + "/pdf").header("Authorization", auth)
                    .retrieve().body(byte[].class);
            assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        });
        // admin dashboard aggregates revenue while the order is paid
        var adminToken = token("admin@shopnexus.app", true);
        var paidDashboard = http.get().uri("/api/admin/dashboard").header("Authorization", adminToken).retrieve().body(MAP);
        var daily = (List<?>) ((Map<String, Object>) paidDashboard.get("orders")).get("daily");
        assertThat(daily).hasSize(1);

        var emptyCart = http.get().uri("/api/cart").header("Authorization", auth).retrieve().body(MAP);
        assertThat(emptyCart.get("count")).isEqualTo(0);

        // customer cancels before shipping → stock restored, invoice void
        var cancelled = http.post().uri("/api/orders/" + orderNumber + "/cancel").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("reason", "Changed my mind")).retrieve().body(MAP);
        assertThat(cancelled.get("status")).isEqualTo("cancelled");
        var restocked = http.get().uri("/api/products/" + productId).retrieve().body(MAP);
        assertThat(restocked.get("stock")).isEqualTo(stockBefore);
        await().atMost(Duration.ofSeconds(20)).ignoreExceptions().untilAsserted(() -> {
            var inv = http.get().uri("/api/invoices/by-order/" + orderNumber).header("Authorization", auth)
                    .retrieve().body(MAP);
            assertThat(inv.get("status")).isEqualTo("VOID");
        });

        // admin sees everything
        var admin = token("admin@shopnexus.app", true);
        var dashboard = http.get().uri("/api/admin/dashboard").header("Authorization", admin).retrieve().body(MAP);
        assertThat(((Map<String, Object>) dashboard.get("orders")).get("totalOrders")).isEqualTo(1);
        var notifications = http.get().uri("/api/admin/notifications").header("Authorization", admin).retrieve().body(MAP);
        assertThat((List<?>) notifications.get("items")).isNotEmpty();
    }

    @Test
    void adminEndpointsRequireAdminRole() {
        var customer = token("someone@example.com", false);
        try {
            http.get().uri("/api/admin/dashboard").header("Authorization", customer).retrieve().body(MAP);
            org.junit.jupiter.api.Assertions.fail("expected 403");
        } catch (RestClientResponseException e) {
            assertThat(e.getStatusCode().value()).isEqualTo(403);
        }
    }

    @Test
    void cannotOversell() {
        var auth = token("greedy@example.com", false);
        try {
            http.post().uri("/api/cart/items").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("productId", 4, "qty", 10)).retrieve().body(MAP); // product 4 has 9 in stock
            org.junit.jupiter.api.Assertions.fail("expected 409");
        } catch (RestClientResponseException e) {
            assertThat(e.getStatusCode().value()).isEqualTo(409);
        }
    }
}
