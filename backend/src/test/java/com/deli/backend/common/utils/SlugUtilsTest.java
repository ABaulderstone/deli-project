package com.deli.backend.common.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Checks {@link SlugUtils} against {@code shared/slug-cases.json}, the table the CRM's
 * {@code slugify.test.ts} also reads, so the server and the CRM's preview always agree.
 */
class SlugUtilsTest {

    // tests run from backend/, so the shared folder is one level up
    private static final Path CASES = Path.of("..", "shared", "slug-cases.json");

    static Stream<Arguments> sharedCases() throws IOException {
        JsonNode root = JsonMapper.builder().build().readTree(Files.readString(CASES));
        List<Arguments> cases = new ArrayList<>();
        for (JsonNode pair : root.get("cases")) {
            cases.add(Arguments.of(pair.get(0).asString(), pair.get(1).asString()));
        }
        return cases.stream();
    }

    @ParameterizedTest(name = "\"{0}\" -> \"{1}\"")
    @MethodSource("sharedCases")
    void slugify_matchesTheSharedTable(String input, String expected) {
        assertThat(SlugUtils.slugify(input)).isEqualTo(expected);
    }
}
