/**
 * Admin back-office: cross-module dashboard. Read-only composition of the other modules' public APIs;
 * module-specific admin endpoints live with each module under {@code /api/admin/**}.
 */
@ApplicationModule(displayName = "Admin")
package com.shopnexus.admin;

import org.springframework.modulith.ApplicationModule;
