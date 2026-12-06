/*
 * Copyright (C) 2026 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The semantic-search endpoint on Spring MVC, driven through Spring MVC itself with the AssertJ-based
 * {@link MockMvcTester}, so no servlet type appears in the test.
 *
 * @author Malcolm Rozé
 */
class SemanticSearchMvcControllerTest {

    /** The route. */
    private static final String ROUTE = "/notes/semantic-search";

    /** The query parameter. */
    private static final String QUERY_PARAM = "q";

    /** The query the tests ask. */
    private static final String SONGS = "sad songs";

    /** The first owner. */
    private static final String ALICE = "alice";

    /** The message of the neutral failure. */
    private static final String FAILED = "embedding failed";

    /** The mode member of an unavailable answer. */
    private static final String UNAVAILABLE_MODE = "\"mode\":\"unavailable\"";

    /** An overload status. */
    private static final int OVERLOADED = 503;

    /** A refused-request status. */
    private static final int REFUSED = 400;

    /** Seconds until the quota refills. */
    private static final int RESUME_IN = 120;

    /** The store and collection. */
    private SearchFixture fixture;

    /** The Spring MVC under test. */
    private MockMvcTester mvc;

    @BeforeEach
    void setUp() {

        fixture = new SearchFixture();
        mvc = MockMvcTester.of(new SemanticSearchMvcController(fixture.handler()));
    }

    private MockMvcTester.MockMvcRequestBuilder asAlice(final String route, final String query) {

        return mvc.get().uri(route).param(QUERY_PARAM, query).principal(() -> ALICE);
    }

    @Test
    void shouldRankTheCallersRowsAsSemanticJson() {

        assertThat(asAlice(ROUTE, SONGS).exchange()).hasStatus(HttpStatus.OK)
            .bodyText()
            .contains("\"mode\":\"semantic\"")
            .contains("\"id\":\"a1\"")
            .doesNotContain("b1");
    }

    @Test
    void shouldAnswer400WithTheCodeAndTheLimitWhenTheQueryIsTooLong() {

        assertThat(asAlice(ROUTE, "x".repeat(SearchFixture.MAX_QUERY + 1)).exchange()).hasStatus(HttpStatus.BAD_REQUEST)
            .bodyText()
            .contains("\"code\":\"query_too_long\"")
            .contains("\"maxLength\":" + SearchFixture.MAX_QUERY)
            .doesNotContain("xxxx");
    }

    @Test
    void shouldAnswer400WhenTheQueryIsMissing() {

        assertThat(mvc.get().uri(ROUTE).principal(() -> ALICE).exchange()).hasStatus(HttpStatus.BAD_REQUEST)
            .bodyText()
            .contains("\"code\":\"query_blank\"");
    }

    @Test
    void shouldAnswer401WhenTheCallerIsAnonymous() {

        assertThat(mvc.get().uri(ROUTE).param(QUERY_PARAM, SONGS).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(fixture.vectors().embeddings()).isZero();
    }

    @Test
    void shouldAnswer403WhenTheCollectionRefusesTheCaller() {

        assertThat(mvc.get().uri(ROUTE).param(QUERY_PARAM, SONGS).principal(() -> "mallory").exchange())
            .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(fixture.vectors().embeddings()).isZero();
    }

    @Test
    void shouldAnswer404WhenTheCollectionIsUnknown() {

        assertThat(asAlice("/nothing/semantic-search", SONGS).exchange()).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldAnswer503WhenNoModelIsConfigured() {

        fixture.vectors().failWith(new AiUnavailable("no model"));

        assertThat(asAlice(ROUTE, SONGS).exchange()).hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
            .bodyText()
            .contains(UNAVAILABLE_MODE)
            .contains("\"reason\":\"ai_unavailable\"");
    }

    @Test
    void shouldAnswer429WithRetryAfterWhenTheQuotaIsSpent() {

        fixture.vectors().failWith(new QuotaExhausted("rpd", Instant.now().plusSeconds(RESUME_IN)));

        assertThat(asAlice(ROUTE, SONGS).exchange()).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
            .headers()
            .containsHeader(HttpHeaders.RETRY_AFTER);
        assertThat(asAlice(ROUTE, SONGS).exchange()).bodyText().contains("\"reason\":\"ai_quota_exhausted\"");
    }

    @Test
    void shouldAnswer503WithTheProviderCodeWhenTheProviderIsOverloaded() {

        fixture.vectors().failWith(AiClientException.of(FAILED, OVERLOADED, null, null));

        assertThat(asAlice(ROUTE, SONGS).exchange()).hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
            .bodyText()
            .contains("\"reason\":\"ai_provider_unavailable\"")
            .contains(UNAVAILABLE_MODE);
    }

    @Test
    void shouldAnswer429WithRetryAfterWhenTheProviderLimitsRequests() {

        fixture.vectors()
            .failWith(
                AiClientException.of(FAILED, AiClientException.TOO_MANY_REQUESTS, Duration.ofSeconds(RESUME_IN), null));

        assertThat(asAlice(ROUTE, SONGS).exchange()).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
            .headers()
            .containsHeader(HttpHeaders.RETRY_AFTER);
    }

    @Test
    void shouldAnswer502WhenTheProviderFailsInAnotherWay() {

        fixture.vectors().failWith(AiClientException.of(FAILED, REFUSED, null, null));

        assertThat(asAlice(ROUTE, SONGS).exchange()).hasStatus(HttpStatus.BAD_GATEWAY);
    }
}
