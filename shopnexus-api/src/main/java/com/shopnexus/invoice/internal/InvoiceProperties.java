package com.shopnexus.invoice.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Seller details printed on every invoice. */
@ConfigurationProperties("shopnexus.invoice")
public record InvoiceProperties(String prefix, String sellerName, String sellerAddress, String sellerEmail) {

    public InvoiceProperties {
        prefix = prefix == null ? "INV" : prefix;
        sellerName = sellerName == null ? "ShopNexus Retail" : sellerName;
        sellerAddress = sellerAddress == null ? "Bengaluru, Karnataka, India" : sellerAddress;
        sellerEmail = sellerEmail == null ? "support@shopnexus.app" : sellerEmail;
    }
}
