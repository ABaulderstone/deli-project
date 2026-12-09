package com.deli.backend.shop;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.CanManageCatalog;
import com.deli.backend.shop.dtos.BannerResponse;
import com.deli.backend.shop.dtos.UpdateBannerRequest;

import jakarta.validation.Valid;

/**
 * The storefront's banner, edited on the CRM's "Shop details" page and published in
 * {@code GET /public/catalog}. Any staff role reads it; catalogue editors change it.
 */
@RestController
@RequestMapping("/shop/banner")
public class SiteBannerController {

    private final SiteBannerService siteBannerService;

    public SiteBannerController(SiteBannerService siteBannerService) {
        this.siteBannerService = siteBannerService;
    }

    @GetMapping
    public ResponseEntity<BannerResponse> get() {
        return ResponseEntity.ok(siteBannerService.get());
    }

    @PutMapping
    @CanManageCatalog
    public ResponseEntity<BannerResponse> replace(@RequestBody @Valid UpdateBannerRequest data) {
        return ResponseEntity.ok(siteBannerService.replace(data));
    }
}
