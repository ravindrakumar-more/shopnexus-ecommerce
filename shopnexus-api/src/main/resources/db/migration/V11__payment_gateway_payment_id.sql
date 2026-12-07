-- PayNexus distinguishes the checkout session (cks_..., stored in gateway_ref) from the resulting
-- payment (pay_...), which is what refunds and server-side verification address.
ALTER TABLE payment.payments ADD COLUMN gateway_payment_id VARCHAR(100);
CREATE UNIQUE INDEX uq_payments_gateway_payment_id ON payment.payments (gateway_payment_id) WHERE gateway_payment_id IS NOT NULL;
