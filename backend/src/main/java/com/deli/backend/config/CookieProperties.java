package com.deli.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cookie attributes that differ per environment ({@code app.cookies.*}).
 *
 * @param secure     sets the {@code Secure} flag on auth and CSRF cookies. Defaults to {@code true};
 *                   only local dev over plain HTTP turns it off.
 * @param csrfDomain domain for the {@code XSRF-TOKEN} cookie, so a frontend on a sibling subdomain
 *                   (crm.deli.com) can read it and echo it back in {@code X-XSRF-TOKEN}. Blank means
 *                   host-only. Auth cookies are always host-only and never use this.
 */
@ConfigurationProperties("app.cookies")
public record CookieProperties(@DefaultValue("true") boolean secure, String csrfDomain) {

    public CookieProperties {
        // RFC 6265 ignores a leading dot, and some cookie validators reject it, so normalise it away
        if (csrfDomain != null) {
            csrfDomain = csrfDomain.strip();
            csrfDomain = csrfDomain.startsWith(".") ? csrfDomain.substring(1) : csrfDomain;
            csrfDomain = csrfDomain.isEmpty() ? null : csrfDomain;
        }
    }
}
