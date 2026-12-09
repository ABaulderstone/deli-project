package com.deli.backend.shop.dtos;

import java.util.UUID;

/**
 * The banner's link for staff: {@code id} and {@code name} of the product or category ({@code null}
 * for HOURS), so the CRM can show what's chosen without another request.
 */
public record BannerLinkResponse(String type, UUID id, String name) {
}
