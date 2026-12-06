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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.Allowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The run-now route: who may call it, what it answers, and that a refused caller changes nothing.
 */
@DisplayName("EnrichmentAdminController")
class EnrichmentAdminControllerTest {

    /** The role the properties name. */
    private static final String ROLE = "OPERATOR";

    /** A source name no source has. */
    private static final String UNKNOWN = "unknown";

    /** One more than the longest name a source may have. */
    private static final int TOO_LONG = 65;

    /** The member of an answer that names the run. */
    private static final String RUN = "run";

    /** The role of the route. */
    private static final String OPERATOR = "ROLE_OPERATOR";

    /** The authority of an ordinary user. */
    private static final String USER = "ROLE_USER";

    /** The reason of a run that queued batches. */
    private static final String QUEUED = "QUEUED";

    /** The reason of a run stopped by the quota. */
    private static final String QUOTA_EXHAUSTED = "QUOTA_EXHAUSTED";

    /** A failure text that must never reach a response. */
    private static final String SECRET = "jdbc:postgresql://secret-host/db";

    /** An identifier no row has. */
    private static final String GHOST = "ghost";

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-04T00:00:00Z");

    /** The source. */
    private final Stubs.Source source = new Stubs.Source();

    /** The queue. */
    private final Stubs.Queue queue = new Stubs.Queue();

    /** The allowance of the budget. */
    private Allowance allowance = Allowance.unlimited();

    /** The model. */
    private final ReactiveAiStructuredPort model = Stubs.model();

    /** The engine. */
    private final EnrichmentEngine engine = new EnrichmentEngine(List.of(source), model, queue,
        () -> Mono.fromSupplier(() -> allowance), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

    /** The controller. */
    private final EnrichmentAdminController controller = new EnrichmentAdminController(engine, settings());

    private static AiEnrichmentProperties settings() {

        return new AiEnrichmentProperties(true, 0, Duration.ofMinutes(1),
            new AiEnrichmentProperties.Retry(1, Duration.ZERO, Duration.ZERO),
            new AiEnrichmentProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO), new AdminProperties.Group(ROLE));
    }

    private static <T> Mono<T> as(final String authority, final Mono<T> call) {

        return call.contextWrite(ReactiveSecurityContextHolder
            .withAuthentication(new TestingAuthenticationToken("someone", "secret", authority)));
    }

    @Test
    @DisplayName("should answer 401 when nobody is signed in and touch nothing")
    void shouldAnswerUnauthorizedWhenNobodyIsSignedIn() {

        StepVerifier.create(controller.run(Stubs.NAME))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED))
            .verifyComplete();
        assertThat(source.reads()).isZero();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 403 when the caller lacks the role and touch nothing")
    void shouldAnswerForbiddenWhenTheCallerLacksTheRole() {

        StepVerifier.create(as(USER, controller.run(Stubs.NAME))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody()).isEqualTo(AdminError.forbidden());
        }).verifyComplete();
        assertThat(source.reads()).isZero();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should decide before looking at the name, so a refused caller cannot probe which sources exist")
    void shouldAnswerForbiddenBeforeLookingUpTheSource() {

        StepVerifier.create(as(USER, controller.run(UNKNOWN)))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
        StepVerifier.create(as(USER, controller.run("a b")))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
    }

    @Test
    @DisplayName("should run the sweep and answer the counts when the caller holds the role")
    void shouldRunTheSweepWhenTheCallerHoldsTheRole() {

        StepVerifier.create(as(OPERATOR, controller.run(Stubs.NAME))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).usingRecursiveComparison()
                .ignoringFields(RUN)
                .isEqualTo(new SweepView(Stubs.NAME, QUEUED, 1, 1, null, RunRefs.ANY_RUN));
        }).verifyComplete();
        assertThat(queue.offered()).isEqualTo(1);
    }

    @Test
    @DisplayName("should answer when the quota is exhausted with the instant it opens and queue nothing")
    void shouldAnswerQuotaExhaustedWhenTheQuotaIsSpent() {

        allowance = Allowance.none(RESUME);

        StepVerifier.create(as(OPERATOR, controller.run(Stubs.NAME)))
            .assertNext(response -> assertThat(response.getBody()).usingRecursiveComparison()
                .ignoringFields(RUN)
                .isEqualTo(new SweepView(Stubs.NAME, QUOTA_EXHAUSTED, 0, 0, RESUME, RunRefs.ANY_RUN)))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 404 for a name no source has or that is not a valid name")
    void shouldAnswerNotFoundWhenTheSourceIsUnknown() {

        for (final String name: List.of(UNKNOWN, "a b", "x".repeat(TOO_LONG), "../etc")) {

            StepVerifier.create(as(OPERATOR, controller.run(name))).assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                assertThat(response.getBody()).isEqualTo(EnrichmentAdminController.sourceNotFound());
            }).verifyComplete();
        }
        assertThat(source.reads()).isZero();
    }

    @Test
    @DisplayName("should answer 500 with a fixed body that leaks nothing when the sweep fails")
    void shouldAnswerFixedErrorWhenTheSweepFails() {

        final EnrichmentEngine failing = new EnrichmentEngine(List.of(source), model, queue,
            () -> Mono.error(new IllegalStateException(SECRET)), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        final EnrichmentAdminController broken = new EnrichmentAdminController(failing, settings());

        StepVerifier.create(as(OPERATOR, broken.run(Stubs.NAME))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getBody()).isEqualTo(AdminError.runFailed());
        }).verifyComplete();
    }

    @Test
    @DisplayName("should refuse the enqueue route before reading the body when the caller lacks the role")
    void shouldRefuseTheEnqueueBeforeReadingTheBodyWhenTheCallerLacksTheRole() {

        final Mono<EnqueueRequest> unread = Mono.error(new AssertionError("the body must not be read"));

        StepVerifier.create(controller.enqueue(Stubs.NAME, unread))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED))
            .verifyComplete();
        StepVerifier.create(as(USER, controller.enqueue(UNKNOWN, unread)))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should enqueue the rows and answer the counts when the caller holds the role")
    void shouldEnqueueTheRowsWhenTheCallerHoldsTheRole() {

        StepVerifier.create(as(OPERATOR, controller.enqueue(Stubs.NAME, body(Stubs.ROW, Stubs.ENRICHED))))
            .assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(response.getBody()).usingRecursiveComparison()
                    .ignoringFields(RUN)
                    .isEqualTo(new EnqueueView(Stubs.NAME, QUEUED, 1, 1, 1, 0, null, RunRefs.ANY_RUN));
            })
            .verifyComplete();
        assertThat(queue.offered()).isEqualTo(1);
    }

    @Test
    @DisplayName("should answer the deferred rows and the instant the quota opens when it is exhausted")
    void shouldAnswerQuotaExhaustedWhenEnqueuingWithTheQuotaSpent() {

        allowance = Allowance.none(RESUME);

        StepVerifier.create(as(OPERATOR, controller.enqueue(Stubs.NAME, body(Stubs.ROW))))
            .assertNext(response -> assertThat(response.getBody()).usingRecursiveComparison()
                .ignoringFields(RUN)
                .isEqualTo(new EnqueueView(Stubs.NAME, QUOTA_EXHAUSTED, 0, 0, 0, 1, RESUME, RunRefs.ANY_RUN)))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 404 naming the identifiers no row has, and queue nothing")
    void shouldAnswerRowNotFoundWhenAnIdIsUnknown() {

        StepVerifier.create(as(OPERATOR, controller.enqueue(Stubs.NAME, body(Stubs.ROW, GHOST))))
            .assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                assertThat(response.getBody()).isEqualTo(RowsNotFound.of(List.of(GHOST)));
            })
            .verifyComplete();
        StepVerifier.create(as(OPERATOR, controller.enqueue(UNKNOWN, body(Stubs.ROW))))
            .assertNext(
                response -> assertThat(response.getBody()).isEqualTo(EnrichmentAdminController.sourceNotFound()))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 400 for no identifier, a null one, an invalid one, or too many")
    void shouldAnswerBadRequestWhenTheIdsCannotBeEnqueued() {

        final List<
            Mono<
                EnqueueRequest>> bodies
                    = List
                        .of(Mono.just(new EnqueueRequest(null)), body(),
                            Mono.just(new EnqueueRequest(Collections.singletonList(null))), body("a b"),
                            Mono.just(new EnqueueRequest(IntStream
                                .rangeClosed(0,
                                    EnrichmentDefinition.DEFAULT_BATCH_SIZE
                                        * EnrichmentDefinition.DEFAULT_BATCHES_PER_RUN)
                                .mapToObj(index -> "r" + index)
                                .toList())));

        for (final Mono<EnqueueRequest> request: bodies) {

            StepVerifier.create(as(OPERATOR, controller.enqueue(Stubs.NAME, request))).assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(response.getBody()).isEqualTo(EnrichmentAdminController.invalidIds());
            }).verifyComplete();
        }
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 500 with a fixed body that leaks nothing when the enqueue fails")
    void shouldAnswerFixedErrorWhenTheEnqueueFails() {

        final EnrichmentEngine failing = new EnrichmentEngine(List.of(source), model, queue,
            () -> Mono.error(new IllegalStateException(SECRET)), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        final EnrichmentAdminController broken = new EnrichmentAdminController(failing, settings());

        StepVerifier.create(as(OPERATOR, broken.enqueue(Stubs.NAME, body(Stubs.ROW)))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getBody()).isEqualTo(AdminError.runFailed());
        }).verifyComplete();
    }

    private static Mono<EnqueueRequest> body(final String... ids) {

        return Mono.just(new EnqueueRequest(List.of(ids)));
    }

    @Test
    @DisplayName("should list the sources with the fields the model may see for the role, and refuse others")
    void shouldListTheSourcesForTheRoleOnly() {

        StepVerifier.create(controller.sources())
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED))
            .verifyComplete();
        StepVerifier.create(as(USER, controller.sources()))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
        StepVerifier.create(as(OPERATOR, controller.sources())).assertNext(this::assertListed).verifyComplete();
    }

    private void assertListed(final ResponseEntity<Object> response) {

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
            .isEqualTo(Map.of("sources", List.of(new SourceView(Stubs.NAME, 1, EnrichmentDefinition.DEFAULT_BATCH_SIZE,
                EnrichmentDefinition.DEFAULT_BATCHES_PER_RUN, List.of(Stubs.TITLE)))));
    }
}
