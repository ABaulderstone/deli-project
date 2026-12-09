package com.deli.backend.shop;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.CanManageCatalog;
import com.deli.backend.shop.dtos.OpeningHoursResponse;
import com.deli.backend.shop.dtos.UpdateOpeningHoursRequest;

import jakarta.validation.Valid;

/**
 * The shop's opening hours, edited in the CRM's "Shop details" page and published in
 * {@code GET /public/catalog}. Any staff role reads them; catalogue editors change them.
 */
@RestController
@RequestMapping("/shop/hours")
public class OpeningHoursController {

    private final OpeningHoursService openingHoursService;

    public OpeningHoursController(OpeningHoursService openingHoursService) {
        this.openingHoursService = openingHoursService;
    }

    @GetMapping
    public ResponseEntity<OpeningHoursResponse> get() {
        return ResponseEntity.ok(OpeningHoursResponse.from(openingHoursService.week()));
    }

    @PutMapping
    @CanManageCatalog
    public ResponseEntity<OpeningHoursResponse> replace(@RequestBody @Valid UpdateOpeningHoursRequest data) {
        return ResponseEntity.ok(OpeningHoursResponse.from(openingHoursService.replace(data)));
    }
}
