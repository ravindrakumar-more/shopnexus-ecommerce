package com.shopnexus.order.web.dto;

import com.shopnexus.payment.PaymentApi.PaymentSession;

public record CheckoutResponse(OrderDto order, PaymentSession payment) {
}
