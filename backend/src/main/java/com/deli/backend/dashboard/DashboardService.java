package com.deli.backend.dashboard;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.dashboard.dtos.DashboardSummaryResponse;
import com.deli.backend.dashboard.dtos.DashboardSummaryResponse.Attention;
import com.deli.backend.dashboard.dtos.DashboardSummaryResponse.Counts;
import com.deli.backend.enquiry.EnquiryRepository;
import com.deli.backend.enquiry.entities.EnquiryStatus;

/** Catalogue health numbers for the CRM's dashboard. */
@Service
public class DashboardService {

    /** How many products each "needs attention" list names; {@code count} is always the full number. */
    static final int ATTENTION_LIST_SIZE = 10;
    static final int RECENTLY_CHANGED_SIZE = 5;

    private final DashboardRepository repo;
    private final EnquiryRepository enquiries;

    public DashboardService(DashboardRepository repo, EnquiryRepository enquiries) {
        this.repo = repo;
        this.enquiries = enquiries;
    }

    /**
     * One read-only transaction, so the numbers come from the same moments' data as far as the
     * isolation level allows. The lists are fetched whole (a deli's catalogue is small) and
     * counted here, rather than a count query and a limited query each.
     */
    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary() {
        return new DashboardSummaryResponse(
                Counts.from(repo.countProducts()),
                Counts.from(repo.countCategories()),
                attention(repo.findActiveWithoutImage()),
                attention(repo.findActiveWithoutDescription()),
                attention(repo.findActiveWithUnpricedVariant()),
                repo.findRecentlyChanged(Limit.of(RECENTLY_CHANGED_SIZE)),
                enquiries.countByStatus(EnquiryStatus.NEW));
    }

    private static Attention attention(List<ProductRef> products) {
        return new Attention(products.size(), products.stream().limit(ATTENTION_LIST_SIZE).toList());
    }
}
