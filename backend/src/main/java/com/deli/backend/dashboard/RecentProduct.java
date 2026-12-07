package com.deli.backend.dashboard;

import java.time.Instant;
import java.util.UUID;

/** A row of the "recently changed" list. */
public record RecentProduct(UUID id, String name, boolean active, Instant updatedAt) {
}
