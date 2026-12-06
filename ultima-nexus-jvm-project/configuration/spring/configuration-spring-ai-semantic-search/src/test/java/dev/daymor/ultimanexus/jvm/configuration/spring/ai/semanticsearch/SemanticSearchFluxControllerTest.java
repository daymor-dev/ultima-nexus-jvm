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

import java.security.Principal;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.server.WebFilter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The semantic-search endpoint on WebFlux.
 *
 * @author Malcolm Rozé
 */
class SemanticSearchFluxControllerTest {

    /** The route segment of the collection. */
    private static final String COLLECTION = "notes";

    /** The query the tests ask. */
    private static final String SONGS = "sad songs";

    /** The header naming the caller in these tests. */
    private static final String AS = "X-Test-Caller";

    /** The first owner. */
    private static final String ALICE = "alice";

    /** The status of a spent quota. */
    private static final int TOO_MANY = 429;

    /** The status of an unavailable AI. */
    private static final int UNAVAILABLE = 503;

    /** The message of the neutral failure. */
    private static final String FAILED = "embedding failed";

    /** An overload status. */
    private static final int OVERLOADED = 503;

    /** A refused-request status. */
    private static final int REFUSED = 400;

    /** Seconds until the quota refills. */
    private static final int RESUME_IN = 120;

    /** The store and collection. */
    private SearchFixture fixture;

    /** The client bound to the controller. */
    private WebTestClient client;

    @BeforeEach
    void setUp() {

        fixture = new SearchFixture();
        final WebFilter authenticate = (exchange, chain) -> {

            final String name = exchange.getRequest().getHeaders().getFirst(AS);

            if (name == null) {

                return chain.filter(exchange);
            }

            final Principal who = () -> name;
            return chain.filter(exchange.mutate().principal(Mono.just(who)).build());
        };
        client = WebTestClient.bindToController(new SemanticSearchFluxController(fixture.handler()))
            .webFilter(authenticate)
            .build();
    }

    private WebTestClient.ResponseSpec search(final String collection, final String query, final String caller) {

        return client.get()
            .uri(builder -> builder.path("/{c}/semantic-search").queryParam("q", query).build(collection))
            .header(AS, caller)
            .exchange();
    }

    @Test
    void shouldRankTheCallersRowsAsSemanticJson() {

        final String body = search(COLLECTION, SONGS, ALICE).expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).contains("\"mode\":\"semantic\"").contains("\"id\":\"a1\"").doesNotContain("b1");
    }

    @Test
    void shouldAnswer400WithTheCodeWhenTheQueryIsTooLong() {

        final String body = search(COLLECTION, "x".repeat(SearchFixture.MAX_QUERY + 1), ALICE).expectStatus()
            .isBadRequest()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).contains("\"code\":\"query_too_long\"").contains("\"maxLength\":" + SearchFixture.MAX_QUERY);
    }

    @Test
    void shouldAnswer401WhenTheCallerIsAnonymous() {

        client.get().uri("/notes/semantic-search?q=" + SONGS).exchange().expectStatus().isUnauthorized();

        assertThat(fixture.vectors().embeddings()).isZero();
    }

    @Test
    void shouldAnswer403WhenTheCollectionRefusesTheCaller() {

        search(COLLECTION, SONGS, "mallory").expectStatus().isForbidden();
    }

    @Test
    void shouldAnswer404WhenTheCollectionIsUnknown() {

        search("nothing", SONGS, ALICE).expectStatus().isNotFound();
    }

    @Test
    void shouldAnswer503WhenNoModelIsConfigured() {

        fixture.vectors().failWith(new AiUnavailable("no model"));

        search(COLLECTION, SONGS, ALICE).expectStatus().isEqualTo(UNAVAILABLE);
    }

    @Test
    void shouldAnswer429WithRetryAfterWhenTheQuotaIsSpent() {

        fixture.vectors().failWith(new QuotaExhausted("rpd", Instant.now().plusSeconds(RESUME_IN)));

        final String retry = search(COLLECTION, SONGS, ALICE).expectStatus()
            .isEqualTo(TOO_MANY)
            .returnResult(String.class)
            .getResponseHeaders()
            .getFirst(HttpHeaders.RETRY_AFTER);

        assertThat(Long.parseLong(retry)).isBetween(1L, (long) RESUME_IN);
    }

    @Test
    void shouldAnswer503WithTheProviderCodeWhenTheProviderIsOverloaded() {

        fixture.vectors().failWith(AiClientException.of(FAILED, OVERLOADED, null, null));

        final String body = search(COLLECTION, SONGS, ALICE).expectStatus()
            .isEqualTo(UNAVAILABLE)
            .returnResult(String.class)
            .getResponseBody()
            .blockFirst();

        assertThat(body).contains("\"reason\":\"ai_provider_unavailable\"").contains("\"mode\":\"unavailable\"");
    }

    @Test
    void shouldAnswer429WithRetryAfterWhenTheProviderLimitsRequests() {

        fixture.vectors()
            .failWith(
                AiClientException.of(FAILED, AiClientException.TOO_MANY_REQUESTS, Duration.ofSeconds(RESUME_IN), null));

        final String retry = search(COLLECTION, SONGS, ALICE).expectStatus()
            .isEqualTo(TOO_MANY)
            .returnResult(String.class)
            .getResponseHeaders()
            .getFirst(HttpHeaders.RETRY_AFTER);

        assertThat(Long.parseLong(retry)).isBetween(1L, (long) RESUME_IN);
    }

    @Test
    void shouldAnswer502WhenTheProviderFailsInAnotherWay() {

        fixture.vectors().failWith(AiClientException.of(FAILED, REFUSED, null, null));

        search(COLLECTION, SONGS, ALICE).expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY);
    }
}
