package com.deli.backend.storefront;

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.storefront.dtos.PublicCatalog;

/**
 * Anonymous, world-readable storefront data for the Astro build ({@code GET /public/**} is
 * {@code permitAll} in {@code SecurityConfiguration}; other methods are denied). Responses may be
 * cached by anyone for a minute; {@code PublicEtagConfiguration} adds an ETag so revalidation
 * returns 304 without a body.
 */
@RestController
@RequestMapping("/public")
public class StorefrontController {

    static final CacheControl CACHE = CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic();

    private final StorefrontService storefrontService;

    public StorefrontController(StorefrontService storefrontService) {
        this.storefrontService = storefrontService;
    }

    @GetMapping("/catalog")
    public ResponseEntity<PublicCatalog> catalog() {
        return ResponseEntity.ok().cacheControl(CACHE).body(storefrontService.catalog());
    }
}
