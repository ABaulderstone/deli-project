package com.deli.backend.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Who may change the catalog (categories, products, variants, ...): all staff roles. Editors have
 * the same catalog permissions as admins. Only user management is admin-only, via
 * {@code @PreAuthorize("hasRole('ADMIN')")}.
 *
 * <p>Put this on every catalog write endpoint, so the rule lives in one place.
 */
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
public @interface CanManageCatalog {
}
