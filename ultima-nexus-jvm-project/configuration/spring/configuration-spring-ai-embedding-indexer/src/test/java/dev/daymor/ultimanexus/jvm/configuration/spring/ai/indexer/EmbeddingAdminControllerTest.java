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
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexObserver;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexAllowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The operator routes: who may call them, what they answer, and that a refused caller changes nothing.
 */
@DisplayName("EmbeddingAdminController")
class EmbeddingAdminControllerTest {

    /** The role the properties name. */
    private static final String ROLE = "OPERATOR";

    /** The authority of the role. */
    private static final String OPERATOR = "ROLE_OPERATOR";

    /** The authority of an ordinary user. */
    private static final String USER = "ROLE_USER";

    /** A name no collection has. */
    private static final String UNKNOWN = "unknown";

    /** The key of the list answer. */
    private static final String COLLECTIONS = "collections";

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-14T00:00:00Z");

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
    private final EmbeddingAdminController controller
        = new EmbeddingAdminController(indexer, settings(), RunFixtures.ROUTES);

    private static AiEmbeddingIndexerProperties settings() {

        return new AiEmbeddingIndexerProperties(true, 0, Duration.ofMinutes(1),
            new AiEmbeddingIndexerProperties.Retry(1, Duration.ZERO, Duration.ZERO),
            new AiEmbeddingIndexerProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO),
            new AdminProperties.Group(ROLE));
    }

    private static <T> Mono<T> as(final String authority, final Mono<T> call) {

        return call.contextWrite(ReactiveSecurityContextHolder
            .withAuthentication(new TestingAuthenticationToken("someone", "secret", authority)));
    }

    private static void answers(final Mono<ResponseEntity<Object>> call, final HttpStatus status) {

        StepVerifier.create(call)
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(status))
            .verifyComplete();
    }

    @Test
    @DisplayName("should answer 401 when nobody is signed in and read or queue nothing")
    void shouldAnswerUnauthorizedWhenNobodyIsSignedIn() {

        answers(controller.run(Stubs.NAME), HttpStatus.UNAUTHORIZED);
        answers(controller.status(Stubs.NAME), HttpStatus.UNAUTHORIZED);
        answers(controller.collections(), HttpStatus.UNAUTHORIZED);
        assertThat(source.reads()).isZero();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 403 without the role, before the name is looked at, and read or queue nothing")
    void shouldAnswerForbiddenWhenTheCallerLacksTheRole() {

        StepVerifier.create(as(USER, controller.run(Stubs.NAME))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody()).isEqualTo(AdminError.forbidden());
        }).verifyComplete();
        answers(as(USER, controller.run(UNKNOWN)), HttpStatus.FORBIDDEN);
        answers(as(USER, controller.status("a b")), HttpStatus.FORBIDDEN);
        assertThat(source.reads()).isZero();
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 404 for a name no collection has, or one outside the allowed characters")
    void shouldAnswerNotFoundForUnknownOrInvalidName() {

        StepVerifier.create(as(OPERATOR, controller.run(UNKNOWN))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody()).isEqualTo(EmbeddingAdminController.collectionNotFound());
        }).verifyComplete();
        final String tooLong = "x".repeat(EmbeddingDefinition.MAX_NAME_LENGTH + 1);

        answers(as(OPERATOR, controller.status(tooLong)), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("should list the collections with their limits")
    void shouldListTheCollections() {

        final CollectionView notes = new CollectionView(Stubs.NAME, 1, EmbeddingDefinition.DEFAULT_BATCH_SIZE,
            EmbeddingDefinition.DEFAULT_BATCHES_PER_RUN, EmbeddingDefinition.DEFAULT_TEXT_CHARS, true);

        StepVerifier.create(as(OPERATOR, controller.collections()))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(Map.of(COLLECTIONS, List.of(notes))))
            .verifyComplete();
    }

    @Test
    @DisplayName("should answer PAUSED to run-now and list the collection as disabled while its source is off")
    void shouldAnswerPausedWhenTheSourceIsSwitchedOff() {

        source.switchTo(false);

        StepVerifier.create(as(OPERATOR, controller.run(Stubs.NAME))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody())
                .isEqualTo(new SweepView(Stubs.NAME, "PAUSED", 0, 0, 0, null, RunFixtures.of(0)));
        }).verifyComplete();
        assertThat(source.reads()).isZero();
        assertThat(queue.offered()).isZero();
        StepVerifier.create(as(OPERATOR, controller.collections()))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(Map.of(COLLECTIONS,
                List.of(new CollectionView(Stubs.NAME, 1, EmbeddingDefinition.DEFAULT_BATCH_SIZE,
                    EmbeddingDefinition.DEFAULT_BATCHES_PER_RUN, EmbeddingDefinition.DEFAULT_TEXT_CHARS, false)))))
            .verifyComplete();
    }

    @Test
    @DisplayName("should count the live rows of a collection")
    void shouldCountTheLiveRows() {

        StepVerifier.create(as(OPERATOR, controller.status(Stubs.NAME)))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(new IndexStatus(Stubs.NAME, 2, 0, 2, 0)))
            .verifyComplete();
    }

    @Test
    @DisplayName("should run one bounded sweep now and answer what it queued")
    void shouldRunOneSweepNow() {

        StepVerifier.create(as(OPERATOR, controller.run(Stubs.NAME)))
            .assertNext(response -> assertThat(response.getBody())
                .isEqualTo(new SweepView(Stubs.NAME, "QUEUED", 1, 2, 0, null, RunFixtures.of(1))))
            .verifyComplete();
        assertThat(queue.offered()).isOne();
    }

    @Test
    @DisplayName("should say when the quota opens instead of queueing when it is spent")
    void shouldReportTheQuotaWhenItIsSpent() {

        allowance = IndexAllowance.none(RESUME);

        StepVerifier.create(as(OPERATOR, controller.run(Stubs.NAME)))
            .assertNext(response -> assertThat(response.getBody())
                .isEqualTo(new SweepView(Stubs.NAME, "QUOTA_EXHAUSTED", 0, 0, 0, RESUME, RunFixtures.of(0))))
            .verifyComplete();
        assertThat(queue.offered()).isZero();
    }
}
