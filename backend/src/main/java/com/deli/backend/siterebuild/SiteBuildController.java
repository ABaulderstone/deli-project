package com.deli.backend.siterebuild;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.CanManageCatalog;
import com.deli.backend.siterebuild.dtos.PublishResponse;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse;

/**
 * The website's builds on the CRM's "Site details" page: any staff role sees the status; catalogue
 * editors (who make the changes) can publish them straight away.
 */
@RestController
@RequestMapping("/site/build")
public class SiteBuildController {

    private final SiteBuilds siteBuilds;

    public SiteBuildController(SiteBuilds siteBuilds) {
        this.siteBuilds = siteBuilds;
    }

    @GetMapping
    public ResponseEntity<SiteBuildResponse> status() {
        return ResponseEntity.ok(siteBuilds.status());
    }

    /** "Publish changes now": builds straight away, cancelling a build that's still waiting. */
    @PostMapping
    @CanManageCatalog
    public ResponseEntity<PublishResponse> publish() {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new PublishResponse(siteBuilds.publishNow()));
    }
}
