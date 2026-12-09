package com.deli.backend.storefront.dtos;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

/**
 * A type-level guard for the public contract: no record in {@code storefront.dtos} may have a
 * component that looks private (prices, cost, margin) or internal (ids, flags, timestamps).
 * Fails before any data exists, as soon as someone adds such a field.
 */
class PublicRecordsTest {

    private static final Pattern PRIVATE = Pattern.compile(
            "(?i).*(price|wholesale|cost|margin|password|email|token).*|id|.*Id|active|createdAt|storageKey");

    private static List<Class<?>> publicRecords() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(Record.class));
        List<Class<?>> records = new ArrayList<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents(PublicCatalog.class.getPackageName())) {
            records.add(Class.forName(candidate.getBeanClassName()));
        }
        return records;
    }

    @Test
    void scannerFindsEveryPublicRecord() throws ClassNotFoundException {
        // if this drops, the scan is broken and the guard below would pass vacuously
        assertThat(publicRecords()).contains(PublicCatalog.class, PublicCategory.class, PublicProduct.class,
                PublicVariant.class, PublicOpeningHours.class, PublicBanner.class, PublicBannerLink.class);
    }

    @Test
    void noComponentLooksPrivate() throws ClassNotFoundException {
        for (Class<?> record : publicRecords()) {
            List<String> names = Arrays.stream(record.getRecordComponents()).map(RecordComponent::getName).toList();
            assertThat(names)
                    .as("components of %s", record.getSimpleName())
                    .noneMatch(name -> PRIVATE.matcher(name).matches());
        }
    }

    @Test
    void guardPatternCatchesTheFieldsItIsFor() {
        assertThat(List.of("price", "wholesalePrice", "costPrice", "marginPercent", "id", "productId", "active",
                "createdAt", "storageKey")).allMatch(name -> PRIVATE.matcher(name).matches());
        assertThat(List.of("name", "slug", "label", "unitSize", "sortOrder", "description", "variants"))
                .noneMatch(name -> PRIVATE.matcher(name).matches());
    }
}
