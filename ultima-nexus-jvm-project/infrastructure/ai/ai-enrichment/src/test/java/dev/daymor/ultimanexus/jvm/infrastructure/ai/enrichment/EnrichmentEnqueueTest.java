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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnqueueResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Enqueue by identifier: at once, deduplicated with the sweep, within the quota, refused with a typed error.
 */
@DisplayName("EnrichmentEngine enqueue")
class EnrichmentEnqueueTest {

    /** The source name. */
    private static final String NAME = "genres";

    /** A row. */
    private static final String FIRST = "a";

    /** Another row. */
    private static final String SECOND = "b";

    /** A third row. */
    private static final String THIRD = "c";

    /** The title of a jazz row. */
    private static final String JAZZ_NIGHT = "Jazz night";

    /** The title of the first row. */
    private static final String ONE = "One";

    /** The title of the second row. */
    private static final String TWO = "Two";

    /** The title of the third row. */
    private static final String THREE = "Three";

    /** The payload of a batch of the first row. */
    private static final String PAYLOAD_A = "1|a";

    /** An identifier no row has. */
    private static final String GHOST = "ghost";

    /** A genre in the vocabulary. */
    private static final String JAZZ = "jazz";

    /** The rows per batch of the fixture. */
    private static final int BATCH = 2;

    /** The batches per run of the fixture. */
    private static final int BATCHES_PER_RUN = 3;

    /** One more character than an identifier may have. */
    private static final int TOO_LONG = 101;

    /** How many callers enqueue the same row at once. */
    private static final int CALLERS = 32;

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-14T00:00:00Z");

    /** The clock. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneOffset.UTC);

    /** The allowance the budget gives. */
    private final AtomicReference<Allowance> allowance = new AtomicReference<>(Allowance.unlimited());

    /** The queue. */
    private final FakeQueue queue = new FakeQueue();

    /** The source. */
    private final FakeSource source = new FakeSource(EnrichmentDefinition.of(NAME, 1)
        .withFields(FakeSource.TITLE)
        .withBatchSize(BATCH)
        .withMaxBatchesPerRun(BATCHES_PER_RUN));

    /** The model, answering jazz for every row it is asked about. */
    private final ScriptedAi ai = new ScriptedAi(prompt -> Mono.just(new Answer(List.of(FIRST, SECOND, THIRD)
        .stream()
        .filter(id -> prompt.user().contains("\"id\":\"" + id + "\""))
        .map(id -> new Answer.Tag(id, JAZZ))
        .toList())));

    /** The engine. */
    private final EnrichmentEngine engine
        = new EnrichmentEngine(List.of(source), ai, queue, () -> Mono.fromSupplier(allowance::get), CLOCK);

    @Test
    @DisplayName("should queue a pending row at once, without waiting for a sweep and without calling the model")
    void shouldQueuePendingRowAtOnceWhenItIsEnqueued() {

        source.row(FIRST, JAZZ_NIGHT);

        final EnqueueResult result = engine.enqueue(NAME, List.of(FIRST)).block();

        assertThat(result).isEqualTo(new EnqueueResult(NAME, EnqueueResult.Reason.QUEUED, 1, 1, 0, 0, null));
        assertThat(queue.accepted()).singleElement().satisfies(job -> {

            assertThat(job.kind()).isEqualTo(EnrichmentEngine.JOB_KIND);
            assertThat(job.key()).isEqualTo(NAME);
            assertThat(job.payload()).isEqualTo(PAYLOAD_A);
        });
        assertThat(ai.prompts()).isEmpty();
    }

    @Test
    @DisplayName("should skip a row that already has a value and queue nothing")
    void shouldSkipTheRowWhenItIsAlreadyEnriched() {

        source.row(FIRST, JAZZ_NIGHT).storedAlready(FIRST, JAZZ);

        assertThat(engine.enqueue(NAME, List.of(FIRST)).block()).isEqualTo(EnqueueResult.nothingPending(NAME, 1));
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should queue only the pending rows and count the others as skipped")
    void shouldQueueOnlyThePendingRowsWhenSomeAreEnriched() {

        source.row(FIRST, ONE).row(SECOND, TWO).storedAlready(SECOND, JAZZ);

        final EnqueueResult result = engine.enqueue(NAME, List.of(FIRST, SECOND, FIRST)).block();

        assertThat(result.queued()).isEqualTo(1);
        assertThat(result.skipped()).isEqualTo(1);
        assertThat(queue.accepted()).extracting(Job::payload).containsExactly(PAYLOAD_A);
    }

    @Test
    @DisplayName("should queue nothing new when the row is enqueued again while its batch waits")
    void shouldQueueNothingNewWhenEnqueuedTwiceWhileTheBatchWaits() {

        source.row(FIRST, ONE);

        engine.enqueue(NAME, List.of(FIRST)).block();
        engine.enqueue(NAME, List.of(FIRST)).block();

        assertThat(queue.accepted()).hasSize(1);
    }

    @Test
    @DisplayName("should queue one job when many callers enqueue the same row at the same time")
    void shouldQueueOneJobWhenCallersEnqueueTheSameRowConcurrently() {

        source.row(FIRST, ONE);

        Flux.range(0, CALLERS)
            .parallel(CALLERS)
            .runOn(Schedulers.parallel())
            .flatMap(caller -> engine.enqueue(NAME, List.of(FIRST)))
            .sequential()
            .blockLast();

        assertThat(queue.accepted()).hasSize(1);
    }

    @Test
    @DisplayName("should join the sweep's batch when the sweep already queued the same rows")
    void shouldQueueNothingNewWhenTheSweepQueuedTheSameBatch() {

        source.row(FIRST, ONE);

        engine.sweep(NAME).block();
        engine.enqueue(NAME, List.of(FIRST)).block();

        assertThat(queue.accepted()).hasSize(1);
    }

    @Test
    @DisplayName("should ask the model once for a row that a sweep and an enqueue put in different batches")
    void shouldAskTheModelOnceWhenTheSweepAndTheEnqueueBatchTheRowDifferently() {

        source.row(FIRST, ONE).row(SECOND, TWO);

        engine.sweep(NAME).block();
        engine.enqueue(NAME, List.of(FIRST)).block();
        queue.accepted().forEach(job -> engine.run(job).block());

        assertThat(queue.accepted()).hasSize(2);
        assertThat(ai.prompts()).hasSize(1);
        assertThat(source.stored()).containsOnlyKeys(FIRST, SECOND);
    }

    @Test
    @DisplayName("should queue the row again once its batch has ended and it is pending again")
    void shouldQueueTheRowAgainWhenItsBatchEndedAndItIsPendingAgain() {

        source.row(FIRST, ONE);

        engine.enqueue(NAME, List.of(FIRST)).block();
        queue.finishAll();
        engine.enqueue(NAME, List.of(FIRST)).block();

        assertThat(queue.accepted()).hasSize(2);
    }

    @Test
    @DisplayName("should defer every row to the sweep and queue nothing when the quota is exhausted")
    void shouldDeferTheRowsWhenTheQuotaIsExhausted() {

        source.row(FIRST, ONE).row(SECOND, TWO);
        allowance.set(Allowance.none(RESUME));

        final EnqueueResult result = engine.enqueue(NAME, List.of(FIRST, SECOND)).block();

        assertThat(result).isEqualTo(new EnqueueResult(NAME, EnqueueResult.Reason.QUOTA_EXHAUSTED, 0, 0, 0, 2, RESUME));
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should queue as many batches as the allowance gives and defer the rest")
    void shouldQueueWithinTheAllowanceAndDeferTheRest() {

        source.row(FIRST, ONE).row(SECOND, TWO).row(THIRD, THREE);
        allowance.set(new Allowance(1, null));

        final EnqueueResult result = engine.enqueue(NAME, List.of(FIRST, SECOND, THIRD)).block();

        assertThat(result).isEqualTo(new EnqueueResult(NAME, EnqueueResult.Reason.QUEUED, 1, BATCH, 0, 1, null));
        assertThat(queue.accepted()).extracting(Job::payload).containsExactly("1|a,b");
    }

    @Test
    @DisplayName("should answer nothing pending for an empty request")
    void shouldAnswerNothingPendingWhenNoIdIsGiven() {

        assertThat(engine.enqueue(NAME, List.of()).block()).isEqualTo(EnqueueResult.nothingPending(NAME, 0));
    }

    @Test
    @DisplayName("should refuse an identifier no row has with a typed error naming it, and queue nothing")
    void shouldRefuseAnUnknownIdWithTypedError() {

        source.row(FIRST, ONE);

        assertThatThrownBy(() -> engine.enqueue(NAME, List.of(FIRST, GHOST)).block())
            .isInstanceOfSatisfying(EnrichmentRequestException.class, refused -> {

                assertThat(refused.reason()).isEqualTo(EnrichmentRequestException.Reason.UNKNOWN_ID);
                assertThat(refused.ids()).containsExactly(GHOST);
                assertThat(refused.getMessage()).doesNotContain(GHOST);
            });
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should refuse an unknown source, an invalid identifier and too many identifiers")
    void shouldRefuseMalformedRequestWithTypedError() {

        final List<String> tooMany
            = IntStream.rangeClosed(0, BATCH * BATCHES_PER_RUN).mapToObj(index -> "r" + index).toList();

        assertThatThrownBy(() -> engine.enqueue("unknown", List.of(FIRST)).block()).isInstanceOfSatisfying(
            EnrichmentRequestException.class,
            refused -> assertThat(refused.reason()).isEqualTo(EnrichmentRequestException.Reason.UNKNOWN_SOURCE));
        assertThatThrownBy(() -> engine.enqueue(NAME, List.of("a b")).block()).isInstanceOfSatisfying(
            EnrichmentRequestException.class,
            refused -> assertThat(refused.reason()).isEqualTo(EnrichmentRequestException.Reason.INVALID_ID));
        assertThatThrownBy(() -> engine.enqueue(NAME, tooMany).block()).isInstanceOfSatisfying(
            EnrichmentRequestException.class,
            refused -> assertThat(refused.reason()).isEqualTo(EnrichmentRequestException.Reason.TOO_MANY_IDS));
        assertThatThrownBy(() -> engine.enqueue(NAME, List.of("x".repeat(TOO_LONG))).block())
            .isInstanceOf(EnrichmentRequestException.class);
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should serve the application's port with the same result as the engine")
    void shouldServeThePortWhenCalledThroughIt() {

        source.row(FIRST, ONE);

        final EnqueueResult result
            = ReactorFlow.toMono(new EngineEnrichmentQueue(engine).enqueue(NAME, List.of(FIRST))).block();

        assertThat(result.reason()).isEqualTo(EnqueueResult.Reason.QUEUED);
        assertThat(queue.accepted()).hasSize(1);
    }
}
