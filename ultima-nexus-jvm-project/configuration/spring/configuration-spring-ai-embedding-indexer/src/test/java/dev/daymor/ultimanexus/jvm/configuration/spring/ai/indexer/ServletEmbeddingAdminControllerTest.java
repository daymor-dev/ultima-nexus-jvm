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
import java.util.concurrent.CompletionStage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexObserver;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexAllowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The embedding routes on the blocking stack answer what the reactive ones do, to the same callers.
 */
@DisplayName("ServletEmbeddingAdminController")
class ServletEmbeddingAdminControllerTest {

    /** The role the properties name. */
    private static final String ROLE = "OPERATOR";

    /** The authority of the role. */
    private static final String OPERATOR = "ROLE_OPERATOR";

    /** The authority of an ordinary user. */
    private static final String USER = "ROLE_USER";

    /** A row of the collection. */
    private static final String ROW = "a";

    /** The collection. */
    private final Stubs.Source source = new Stubs.Source();

    /** The vector store. */
    private final Stubs.Vectors vectors = new Stubs.Vectors();

    /** The queue. */
    private final Stubs.Queue queue = new Stubs.Queue();

    /** The indexer. */
    private final EmbeddingIndexer indexer
        = new EmbeddingIndexer(List.of(source), vectors, vectors, queue, () -> Mono.just(IndexAllowance.unlimited()),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), EmbeddingIndexObserver.NONE);

    /** The controller. */
    private final ServletEmbeddingAdminController controller = new ServletEmbeddingAdminController(indexer,
        new AiEmbeddingIndexerProperties(true, 0, Duration.ofMinutes(1),
            new AiEmbeddingIndexerProperties.Retry(1, Duration.ZERO, Duration.ZERO),
            new AiEmbeddingIndexerProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO),
            new AdminProperties.Group(ROLE)),
        RunFixtures.ROUTES);

    @AfterEach
    void clearTheCaller() {

        SecurityContextHolder.clearContext();
    }

    private static void signedInAs(final String authority) {

        SecurityContextHolder.getContext()
            .setAuthentication(new TestingAuthenticationToken("someone", "secret", authority));
    }

    private static ResponseEntity<Object> answerOf(final CompletionStage<ResponseEntity<Object>> stage) {

        return stage.toCompletableFuture().join();
    }

    @Test
    @DisplayName("should answer 401 without a caller and 403 without the role on every route, and queue nothing")
    void shouldRefuseCallersWithoutTheRole() {

        assertThat(controller.collections().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(answerOf(controller.run(Stubs.NAME)).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        signedInAs(USER);

        assertThat(controller.collections().getBody()).isEqualTo(AdminError.forbidden());
        assertThat(answerOf(controller.status(Stubs.NAME)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(answerOf(controller.run(Stubs.NAME)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(answerOf(controller.reprocess(Stubs.NAME, new EmbeddingReprocessBody(List.of(ROW), null, null)))
            .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should list, count and sweep for the operator")
    void shouldServeTheOperator() {

        signedInAs(OPERATOR);

        assertThat(controller.collections().getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(answerOf(controller.status(Stubs.NAME)).getBody())
            .isEqualTo(new IndexStatus(Stubs.NAME, 2, 0, 2, 0));
        assertThat(answerOf(controller.run(Stubs.NAME)).getBody()).isInstanceOf(SweepView.class);
    }

    @Test
    @DisplayName("should embed rows again and answer the cost, for the operator")
    void shouldReprocessForTheOperator() {

        signedInAs(OPERATOR);

        final ResponseEntity<Object> answer
            = answerOf(controller.reprocess(Stubs.NAME, new EmbeddingReprocessBody(List.of(ROW), null, null)));

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(RunFixtures.resultOf(answer))
            .isEqualTo(new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null));
        assertThat(queue.offered()).isOne();
    }

    @Test
    @DisplayName("should answer the typed refusals of an unknown collection and a malformed body")
    void shouldAnswerTheTypedRefusals() {

        signedInAs(OPERATOR);

        assertThat(
            answerOf(controller.reprocess("nope", new EmbeddingReprocessBody(List.of(ROW), null, null))).getBody())
            .isEqualTo(EmbeddingAdminController.collectionNotFound());
        assertThat(answerOf(controller.reprocess(Stubs.NAME, new EmbeddingReprocessBody(null, null, null))).getBody())
            .isEqualTo(EmbeddingAdmin.invalidReprocess());
        assertThat(queue.offered()).isZero();
    }
}
