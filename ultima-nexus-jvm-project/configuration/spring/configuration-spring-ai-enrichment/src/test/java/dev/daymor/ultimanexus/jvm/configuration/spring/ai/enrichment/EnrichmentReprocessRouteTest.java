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
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessStarted;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.Allowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The reprocess route on the reactive stack: who may call it, what it answers and costs, and that a refused caller
 * changes nothing.
 */
@DisplayName("EnrichmentAdminController reprocess")
class EnrichmentReprocessRouteTest {

    /** The role the properties name. */
    private static final String ROLE = "OPERATOR";

    /** The role of the route. */
    private static final String OPERATOR = "ROLE_OPERATOR";

    /** The authority of an ordinary user. */
    private static final String USER = "ROLE_USER";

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

    /** The engine. */
    private final EnrichmentEngine engine = engineOf(source);

    /** The controller. */
    private final EnrichmentAdminController controller = new EnrichmentAdminController(engine, settings());

    private EnrichmentEngine engineOf(final Stubs.Source offered) {

        return new EnrichmentEngine(List.of(offered), Stubs.model(), queue, () -> Mono.fromSupplier(() -> allowance),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    }

    private static ReprocessStarted started(
        final ReprocessResult.Reason reason, final int batches, final int queued, final int skipped, final int deferred,
        final String after, final Instant resume) {

        return ReprocessStarted.of(new ReprocessResult(reason, batches, queued, skipped, deferred, after, resume),
            RunRefs.ANY_RUN);
    }

    private static AiEnrichmentProperties settings() {

        return new AiEnrichmentProperties(true, 0, Duration.ofMinutes(1),
            new AiEnrichmentProperties.Retry(1, Duration.ZERO, Duration.ZERO),
            new AiEnrichmentProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO), new AdminProperties.Group(ROLE));
    }

    private static Mono<ResponseEntity<Object>> as(final String authority, final Mono<ResponseEntity<Object>> call) {

        return call.contextWrite(ReactiveSecurityContextHolder
            .withAuthentication(new TestingAuthenticationToken("someone", "secret", authority)));
    }

    private static Mono<ReprocessBody> ids(final String... ids) {

        return Mono.just(new ReprocessBody(List.of(ids), null, null, null));
    }

    @Test
    @DisplayName("should refuse a caller without the role before the body is read and queue nothing")
    void shouldRefuseBeforeReadingTheBodyWhenTheCallerLacksTheRole() {

        final Mono<ReprocessBody> unread = Mono.error(new AssertionError("the body must not be read"));

        StepVerifier.create(controller.reprocess(Stubs.NAME, unread))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED))
            .verifyComplete();
        StepVerifier.create(as(USER, controller.reprocess(Stubs.NAME, unread))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody()).isEqualTo(AdminError.forbidden());
        }).verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should redo a row that already has a value and answer the rows and model calls queued")
    void shouldQueueRowHoldingValueAndAnswerTheCost() {

        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, ids(Stubs.ENRICHED))))
            .assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(response.getBody()).usingRecursiveComparison()
                    .ignoringFields("run")
                    .isEqualTo(started(ReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null));
            })
            .verifyComplete();
        assertThat(queue.offered()).isEqualTo(1);
    }

    @Test
    @DisplayName("should queue one page of all rows")
    void shouldQueuePageOfAllRows() {

        final Mono<ReprocessBody> all = Mono.just(new ReprocessBody(null, true, null, null));

        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, all)))
            .assertNext(response -> assertThat(response.getBody()).usingRecursiveComparison()
                .ignoringFields("run")
                .isEqualTo(started(ReprocessResult.Reason.QUEUED, 1, 2, 0, 0, null, null)))
            .verifyComplete();
    }

    @Test
    @DisplayName("should answer the deferred rows and when the quota opens, and queue nothing, when it is spent")
    void shouldAnswerQuotaExhaustedWhenTheQuotaIsSpent() {

        allowance = Allowance.none(RESUME);

        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, ids(Stubs.ROW))))
            .assertNext(response -> assertThat(response.getBody()).usingRecursiveComparison()
                .ignoringFields("run")
                .isEqualTo(started(ReprocessResult.Reason.QUOTA_EXHAUSTED, 0, 0, 0, 1, null, RESUME)))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 404 for an unknown source or rows, 409 for a source that cannot, 400 for a bad request")
    void shouldAnswerTheTypedRefusals() {

        final EnrichmentAdminController plain
            = new EnrichmentAdminController(engineOf(Stubs.Source.withoutReprocessing()), settings());

        StepVerifier.create(as(OPERATOR, controller.reprocess("nope", ids(Stubs.ROW))))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(EnrichmentAdmin.sourceNotFound()))
            .verifyComplete();
        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, ids(GHOST)))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody()).isEqualTo(RowsNotFound.of(List.of(GHOST)));
        }).verifyComplete();
        StepVerifier.create(as(OPERATOR, plain.reprocess(Stubs.NAME, ids(Stubs.ROW)))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(response.getBody()).isEqualTo(EnrichmentAdmin.notReprocessable());
        }).verifyComplete();
        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, ids("a b"))))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(EnrichmentAdmin.invalidIds()))
            .verifyComplete();
        StepVerifier
            .create(
                as(OPERATOR, controller.reprocess(Stubs.NAME, Mono.just(new ReprocessBody(null, null, null, null)))))
            .assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(response.getBody()).isEqualTo(EnrichmentAdmin.invalidReprocess());
            })
            .verifyComplete();
        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, Mono.empty())))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 500 with a fixed body that leaks nothing when the reprocess fails")
    void shouldAnswerFixedErrorWhenTheReprocessFails() {

        final EnrichmentEngine failing = new EnrichmentEngine(List.of(source), Stubs.model(), queue,
            () -> Mono.error(new IllegalStateException("jdbc:postgresql://secret-host/db")),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        final EnrichmentAdminController broken = new EnrichmentAdminController(failing, settings());

        StepVerifier.create(as(OPERATOR, broken.reprocess(Stubs.NAME, ids(Stubs.ROW)))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getBody()).isEqualTo(AdminError.runFailed());
        }).verifyComplete();
    }
}
