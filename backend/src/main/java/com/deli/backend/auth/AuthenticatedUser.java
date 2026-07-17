package com.deli.backend.auth;

import java.util.UUID;

public record AuthenticatedUser(UUID id, String role) {

}
