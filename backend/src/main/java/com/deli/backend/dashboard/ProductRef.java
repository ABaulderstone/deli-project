package com.deli.backend.dashboard;

import java.util.UUID;

/** A product's id and name, all a "needs attention" list needs to link to it. */
public record ProductRef(UUID id, String name) {
}
