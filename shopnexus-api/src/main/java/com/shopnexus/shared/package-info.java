/**
 * Shared kernel: cross-cutting building blocks (errors, caching, security principal, web plumbing) that every
 * module may use. Contains no business logic.
 */
@ApplicationModule(displayName = "Shared Kernel", type = ApplicationModule.Type.OPEN)
package com.shopnexus.shared;

import org.springframework.modulith.ApplicationModule;
