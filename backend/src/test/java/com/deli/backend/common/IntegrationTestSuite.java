package com.deli.backend.common;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import com.deli.backend.auth.JwtService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Sql(scripts = "/sql/cleanup.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
public abstract class IntegrationTestSuite {

    @LocalServerPort
    private int port;

    private final TestFixture testFixture;
    private final JwtService jwtService;
    private final CsrfTokenRepository csrfTokenRepository;

    public IntegrationTestSuite(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        this.testFixture = testFixture;
        this.jwtService = jwtService;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    public TestFixture getTestFixture() {
        return testFixture;
    }

    protected RequestBuilder spec() {
        return new RequestBuilder(this.jwtService, this.testFixture.getAccessTokenFactory(),
                this.csrfTokenRepository, this.port, "http://localhost");
    }
}
