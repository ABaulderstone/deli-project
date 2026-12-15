package com.deli.backend.siterebuild;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import java.net.URI;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@ExtendWith(MockitoExtension.class)
class GitHubWorkflowDispatcherTest {

    private static final URI DISPATCH_URL = URI.create(
            "https://api.github.test/repos/example-owner/example-repo/actions/workflows/deploy-storefront.yml/dispatches");

    @Mock
    private GitHubAppTokens tokens;

    private MockRestServiceServer server;
    private RestClient http;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = SiteRebuildConfiguration.gitHubClient(GitHubTestProperties.properties());
        server = MockRestServiceServer.bindTo(builder).build();
        http = builder.build();
    }

    private GitHubWorkflowDispatcher dispatcher(String repository) {
        return new GitHubWorkflowDispatcher(http, tokens, repository, "deploy-storefront.yml", "develop", 5);
    }

    @Test
    void dispatch_postsTheRefDelayAndReasonWithTheInstallationToken() {
        when(tokens.token()).thenReturn("ghs_token");
        server.expect(requestTo(DISPATCH_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer ghs_token"))
                .andExpect(header("Accept", "application/vnd.github+json"))
                .andExpect(header("X-GitHub-Api-Version", "2022-11-28"))
                .andExpect(content().json(
                        "{\"ref\":\"develop\",\"inputs\":{\"delay_minutes\":\"5\",\"reason\":\"opening hours\"}}", true))
                .andRespond(withNoContent());

        dispatcher("example-owner/example-repo").dispatch(SiteChanges.OPENING_HOURS);

        server.verify();
    }

    @Test
    void dispatch_gitHubRefuses_throws() {
        when(tokens.token()).thenReturn("ghs_token");
        server.expect(requestTo(DISPATCH_URL)).andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT));

        assertThatThrownBy(() -> dispatcher("example-owner/example-repo").dispatch(SiteChanges.PRODUCT))
                .isInstanceOf(HttpClientErrorException.class);
    }

    @Test
    void constructor_repositoryNotOwnerSlashName_fails() {
        assertThatThrownBy(() -> dispatcher("just-a-name"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("owner/name");
    }
}
