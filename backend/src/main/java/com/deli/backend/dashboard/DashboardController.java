package com.deli.backend.dashboard;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.dashboard.dtos.DashboardSummaryResponse;
import com.deli.backend.enquiry.EnquiryInbox;

/** Any staff member may read it: the URL rule's deny-by-default already requires a staff role. */
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final EnquiryInbox enquiryInbox;

    public DashboardController(DashboardService dashboardService, EnquiryInbox enquiryInbox) {
        this.dashboardService = dashboardService;
        this.enquiryInbox = enquiryInbox;
    }

    /**
     * Moves waiting enquiries in from the queue first, so {@code newEnquiries} counts them. That's
     * outside the summary's read-only transaction: the drain saves each one in its own.
     */
    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryResponse> summary() {
        enquiryInbox.drain();
        return ResponseEntity.ok(dashboardService.summary());
    }
}
