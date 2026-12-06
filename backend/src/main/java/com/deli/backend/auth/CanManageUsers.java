package com.deli.backend.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Who may use user management at all: admins, and (through the role hierarchy) the maintainer.
 * Which accounts each may change is decided in {@code UserManagementService}: admins manage
 * editors, the maintainer manages everyone.
 */
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasRole('ADMIN')")
public @interface CanManageUsers {
}
