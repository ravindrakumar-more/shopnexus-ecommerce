/**
 * Identity &amp; access: users (provisioned just-in-time from Auth0 tokens), roles (CUSTOMER / ADMIN) and saved
 * addresses. Owns the {@code identity} schema and the HTTP security configuration.
 */
@ApplicationModule(displayName = "Identity & Access")
package com.shopnexus.identity;

import org.springframework.modulith.ApplicationModule;
