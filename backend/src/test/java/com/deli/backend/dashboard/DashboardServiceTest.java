package com.deli.backend.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Limit;

import com.deli.backend.dashboard.dtos.DashboardSummaryResponse;
import com.deli.backend.enquiry.EnquiryRepository;
import com.deli.backend.enquiry.entities.EnquiryStatus;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private DashboardRepository repo;

    @Mock
    private EnquiryRepository enquiries;

    @InjectMocks
    private DashboardService service;

    private static List<ProductRef> refs(int count) {
        return IntStream.range(0, count).mapToObj(i -> new ProductRef(UUID.randomUUID(), "Product " + i)).toList();
    }

    private void stubEmptyExcept(List<ProductRef> withoutImage) {
        when(repo.countProducts()).thenReturn(new ActiveCounts(null, null));
        when(repo.countCategories()).thenReturn(new ActiveCounts(null, null));
        when(repo.findActiveWithoutImage()).thenReturn(withoutImage);
        when(repo.findActiveWithoutDescription()).thenReturn(List.of());
        when(repo.findActiveWithUnpricedVariant()).thenReturn(List.of());
        when(repo.findRecentlyChanged(Limit.of(DashboardService.RECENTLY_CHANGED_SIZE))).thenReturn(List.of());
    }

    @Test
    void summary_emptyTables_countsAreZeroNotNull() {
        stubEmptyExcept(List.of());

        DashboardSummaryResponse summary = service.summary();

        assertThat(summary.products()).isEqualTo(new DashboardSummaryResponse.Counts(0, 0));
        assertThat(summary.categories()).isEqualTo(new DashboardSummaryResponse.Counts(0, 0));
        assertThat(summary.withoutImage().count()).isZero();
        assertThat(summary.withoutImage().products()).isEmpty();
        assertThat(summary.newEnquiries()).isZero();
    }

    @Test
    void summary_countsNewEnquiries() {
        stubEmptyExcept(List.of());
        when(enquiries.countByStatus(EnquiryStatus.NEW)).thenReturn(3L);

        assertThat(service.summary().newEnquiries()).isEqualTo(3);
    }

    @Test
    void summary_longAttentionList_countsAllButNamesTheFirstTen() {
        List<ProductRef> twelve = refs(12);
        stubEmptyExcept(twelve);

        DashboardSummaryResponse summary = service.summary();

        assertThat(summary.withoutImage().count()).isEqualTo(12);
        assertThat(summary.withoutImage().products()).containsExactlyElementsOf(twelve.subList(0, 10));
    }

    @Test
    void summary_passesCountsAndRecentListThrough() {
        RecentProduct recent = new RecentProduct(UUID.randomUUID(), "Brie", true, Instant.now());
        when(repo.countProducts()).thenReturn(new ActiveCounts(5L, 2L));
        when(repo.countCategories()).thenReturn(new ActiveCounts(3L, 1L));
        when(repo.findActiveWithoutImage()).thenReturn(List.of());
        when(repo.findActiveWithoutDescription()).thenReturn(refs(1));
        when(repo.findActiveWithUnpricedVariant()).thenReturn(refs(2));
        when(repo.findRecentlyChanged(Limit.of(5))).thenReturn(List.of(recent));

        DashboardSummaryResponse summary = service.summary();

        assertThat(summary.products()).isEqualTo(new DashboardSummaryResponse.Counts(5, 2));
        assertThat(summary.categories()).isEqualTo(new DashboardSummaryResponse.Counts(3, 1));
        assertThat(summary.withoutDescription().count()).isEqualTo(1);
        assertThat(summary.withoutPrices().count()).isEqualTo(2);
        assertThat(summary.recentlyChanged()).containsExactly(recent);
        verify(repo).findRecentlyChanged(Limit.of(5));
    }
}
