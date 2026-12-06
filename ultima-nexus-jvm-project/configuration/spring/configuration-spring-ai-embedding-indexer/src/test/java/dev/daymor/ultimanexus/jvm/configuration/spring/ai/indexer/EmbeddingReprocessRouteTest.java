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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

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

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexObserver;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexAllowance;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The reprocess route on the reactive stack: who may call it, what it answers and costs, and that a refused caller
 * changes nothing.
 */
@DisplayName("EmbeddingAdminController reprocess")
class EmbeddingReprocessRouteTest {

    /** The role the properties name. */
    private static final String ROLE = "OPERATOR";

    /** The authority of the role. */
    private static final String OPERATOR = "ROLE_OPERATOR";

    /** The authority of an ordinary user. */
    private static final String USER = "ROLE_USER";

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-14T00:00:00Z");

    /** A row of the collection. */
    private static final String ROW = "a";

    /** The collection. */
    private final Stubs.Source source = new Stubs.Source();

    /** The vector store. */
    private final Stubs.Vectors vectors = new Stubs.Vectors();

    /** The queue. */
    private final Stubs.Queue queue = new Stubs.Queue();

    /** The allowance of the budget. */
    private IndexAllowance allowance = IndexAllowance.unlimited();

    /** The indexer. */
    private final EmbeddingIndexer indexer
        = new EmbeddingIndexer(List.of(source), vectors, vectors, queue, () -> Mono.fromSupplier(() -> allowance),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), EmbeddingIndexObserver.NONE);

    /** The controller. */
    private final EmbeddingAdminController controller = new EmbeddingAdminController(indexer,
        new AiEmbeddingIndexerProperties(true, 0, Duration.ofMinutes(1),
            new AiEmbeddingIndexerProperties.Retry(1, Duration.ZERO, Duration.ZERO),
            new AiEmbeddingIndexerProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO),
            new AdminProperties.Group(ROLE)),
        RunFixtures.ROUTES);

    private static Mono<ResponseEntity<Object>> as(final String authority, final Mono<ResponseEntity<Object>> call) {

        return call.contextWrite(ReactiveSecurityContextHolder
            .withAuthentication(new TestingAuthenticationToken("someone", "secret", authority)));
    }

    private static Mono<EmbeddingReprocessBody> ids(final String... ids) {

        return Mono.just(new EmbeddingReprocessBody(List.of(ids), null, null));
    }

    @Test
    @DisplayName("should refuse a caller without the role before the body is read and queue nothing")
    void shouldRefuseBeforeReadingTheBodyWhenTheCallerLacksTheRole() {

        final Mono<EmbeddingReprocessBody> unread = Mono.error(new AssertionError("the body must not be read"));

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
    @DisplayName("should embed rows again and answer the rows and embedding requests queued")
    void shouldQueueRowsAndAnswerTheCost() {

        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, ids(ROW)))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(RunFixtures.resultOf(response)).isEqualTo(
                new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null));
        }).verifyComplete();
        StepVerifier
            .create(
                as(OPERATOR, controller.reprocess(Stubs.NAME, Mono.just(new EmbeddingReprocessBody(null, true, null)))))
            .assertNext(response -> assertThat(RunFixtures.resultOf(response)).isEqualTo(
                new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUEUED, 1, 2, 0, 0, null, null)))
            .verifyComplete();
        assertThat(queue.offered()).isEqualTo(2);
    }

    @Test
    @DisplayName("should answer paused while the collection is switched off, and the quota when it is spent")
    void shouldAnswerPausedAndQuotaExhausted() {

        source.switchTo(false);

        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, ids(ROW))))
            .assertNext(
                response -> assertThat(RunFixtures.resultOf(response)).isEqualTo(EmbeddingReprocessResult.paused()))
            .verifyComplete();

        source.switchTo(true);
        allowance = IndexAllowance.none(RESUME);

        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, ids(ROW))))
            .assertNext(response -> assertThat(RunFixtures.resultOf(response)).isEqualTo(new EmbeddingReprocessResult(
                EmbeddingReprocessResult.Reason.QUOTA_EXHAUSTED, 0, 0, 0, 1, null, RESUME)))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 404 for an unknown collection and 400 for a request that cannot be queued")
    void shouldAnswerTheTypedRefusals() {

        StepVerifier.create(as(OPERATOR, controller.reprocess("nope", ids(ROW)))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody()).isEqualTo(EmbeddingAdminController.collectionNotFound());
        }).verifyComplete();
        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, ids("a b")))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody()).isEqualTo(EmbeddingAdmin.invalidReprocess());
        }).verifyComplete();
        StepVerifier
            .create(
                as(OPERATOR, controller.reprocess(Stubs.NAME, Mono.just(new EmbeddingReprocessBody(null, null, null)))))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
            .verifyComplete();
        StepVerifier.create(as(OPERATOR, controller.reprocess(Stubs.NAME, Mono.empty())))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 500 with a fixed body that leaks nothing when the reprocess fails")
    void shouldAnswerFixedErrorWhenTheReprocessFails() {

        final EmbeddingIndexer failing = new EmbeddingIndexer(List.of(source), vectors, vectors, queue,
            () -> Mono.error(new IllegalStateException("jdbc:postgresql://secret-host/db")),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), EmbeddingIndexObserver.NONE);
        final EmbeddingAdminController broken = new EmbeddingAdminController(failing,
            new AiEmbeddingIndexerProperties(true, 0, Duration.ofMinutes(1),
                new AiEmbeddingIndexerProperties.Retry(1, Duration.ZERO, Duration.ZERO),
                new AiEmbeddingIndexerProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO),
                new AdminProperties.Group(ROLE)),
            RunFixtures.ROUTES);

        StepVerifier.create(as(OPERATOR, broken.reprocess(Stubs.NAME, ids(ROW)))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getBody()).isEqualTo(AdminError.runFailed());
        }).verifyComplete();
    }
}
