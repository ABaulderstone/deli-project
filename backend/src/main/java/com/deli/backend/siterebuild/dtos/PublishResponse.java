package com.deli.backend.siterebuild.dtos;

import java.time.Instant;

/** {@code POST /site/build}: the build was asked for at {@code requestedAt}; it starts straight away. */
public record PublishResponse(Instant requestedAt) {
}
