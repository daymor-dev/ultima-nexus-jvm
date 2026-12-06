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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessStarted;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.Allowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The enrichment routes on the blocking stack answer what the reactive ones do, to the same callers.
 */
@DisplayName("ServletEnrichmentAdminController")
class ServletEnrichmentAdminControllerTest {

    /** The role the properties name. */
    private static final String ROLE = "OPERATOR";

    /** The authority of the role. */
    private static final String OPERATOR = "ROLE_OPERATOR";

    /** The authority of an ordinary user. */
    private static final String USER = "ROLE_USER";

    /** The reason of a run that queued batches. */
    private static final String QUEUED = "QUEUED";

    /** The source. */
    private final Stubs.Source source = new Stubs.Source();

    /** The queue. */
    private final Stubs.Queue queue = new Stubs.Queue();

    /** The engine. */
    private final EnrichmentEngine engine = new EnrichmentEngine(List.of(source), Stubs.model(), queue,
        () -> Mono.just(Allowance.unlimited()), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

    /** The controller. */
    private final ServletEnrichmentAdminController controller = new ServletEnrichmentAdminController(engine,
        new AiEnrichmentProperties(true, 0, Duration.ofMinutes(1),
            new AiEnrichmentProperties.Retry(1, Duration.ZERO, Duration.ZERO),
            new AiEnrichmentProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO), new AdminProperties.Group(ROLE)));

    @AfterEach
    void clearTheCaller() {

        SecurityContextHolder.clearContext();
    }

    private static void signedInAs(final String authority) {

        SecurityContextHolder.getContext()
            .setAuthentication(new TestingAuthenticationToken("someone", "secret", authority));
    }

    private static
        ResponseEntity<Object> answerOf(final java.util.concurrent.CompletionStage<ResponseEntity<Object>> stage) {

        return stage.toCompletableFuture().join();
    }

    @Test
    @DisplayName("should answer 401 without a caller and 403 without the role on every route, and queue nothing")
    void shouldRefuseCallersWithoutTheRole() {

        assertThat(controller.sources().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(answerOf(controller.run(Stubs.NAME)).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        signedInAs(USER);

        assertThat(controller.sources().getBody()).isEqualTo(AdminError.forbidden());
        assertThat(answerOf(controller.run(Stubs.NAME)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(answerOf(controller.enqueue(Stubs.NAME, new EnqueueRequest(List.of(Stubs.ROW)))).getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(answerOf(controller.reprocess(Stubs.NAME, new ReprocessBody(List.of(Stubs.ROW), null, null, null)))
            .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should list the sources, sweep and enqueue for the operator")
    void shouldServeTheOperator() {

        signedInAs(OPERATOR);

        assertThat(controller.sources().getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(answerOf(controller.run(Stubs.NAME)).getBody()).isInstanceOf(SweepView.class);
        assertThat(answerOf(controller.enqueue(Stubs.NAME, new EnqueueRequest(List.of(Stubs.ROW)))).getBody())
            .usingRecursiveComparison()
            .ignoringFields("run")
            .isEqualTo(new EnqueueView(Stubs.NAME, QUEUED, 1, 1, 0, 0, null, RunRefs.ANY_RUN));
    }

    @Test
    @DisplayName("should redo a row that already has a value and answer the cost, for the operator")
    void shouldReprocessForTheOperator() {

        signedInAs(OPERATOR);

        final ResponseEntity<Object> answer
            = answerOf(controller.reprocess(Stubs.NAME, new ReprocessBody(List.of(Stubs.ENRICHED), null, null, null)));

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(answer.getBody()).usingRecursiveComparison()
            .ignoringFields("run")
            .isEqualTo(ReprocessStarted.of(new ReprocessResult(ReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null),
                RunRefs.ANY_RUN));
        assertThat(queue.offered()).isEqualTo(1);
    }

    @Test
    @DisplayName("should answer the typed refusals of an unknown source and a malformed body")
    void shouldAnswerTheTypedRefusals() {

        signedInAs(OPERATOR);

        assertThat(
            answerOf(controller.reprocess("nope", new ReprocessBody(List.of(Stubs.ROW), null, null, null))).getBody())
            .isEqualTo(EnrichmentAdmin.sourceNotFound());
        assertThat(answerOf(controller.reprocess(Stubs.NAME, new ReprocessBody(null, null, null, null))).getBody())
            .isEqualTo(EnrichmentAdmin.invalidReprocess());
        assertThat(answerOf(controller.enqueue(Stubs.NAME, new EnqueueRequest(null))).getBody())
            .isEqualTo(EnrichmentAdmin.invalidIds());
        assertThat(queue.offered()).isZero();
    }
}
