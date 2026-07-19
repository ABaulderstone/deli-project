package com.deli.backend.auth;

import java.util.UUID;

public record RotatedToken(UUID userId, String newRefreshToken) {
}