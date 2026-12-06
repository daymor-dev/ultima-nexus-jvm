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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reprocess: rows with a value redone on request, an owner's removal left alone unless asked, bounded and within the
 * quota, deduplicated, refused with a typed error.
 */
@DisplayName("EnrichmentEngine reprocess")
class EnrichmentReprocessTest {

    /** The source name. */
    private static final String NAME = "genres";

    /** A row. */
    private static final String FIRST = "a";

    /** Another row. */
    private static final String SECOND = "b";

    /** A third row. */
    private static final String THIRD = "c";

    /** A fourth row. */
    private static final String FOURTH = "d";

    /** The title of every row. */
    private static final String TITLE = "Night";

    /** A genre in the vocabulary. */
    private static final String JAZZ = "jazz";

    /** Another genre in the vocabulary. */
    private static final String ROCK = "rock";

    /** The payload of a reprocess batch of the first two rows. */
    private static final String PAYLOAD_AB = "1f|a,b";

    /** An identifier no row has. */
    private static final String GHOST = "ghost";

    /** An identifier with a space, which no row may have. */
    private static final String SPACED = "bad id";

    /** A fifth row. */
    private static final String FIFTH = "e";

    /** The rows of the fixture a page of all rows covers: two batches of two. */
    private static final int PAGE = 4;

    /** The payload of a reprocess batch of the first row. */
    private static final String PAYLOAD_A = "1f|a";

    /** The payload of a reprocess batch of the first row that includes reverted rows. */
    private static final String PAYLOAD_A_REVERTED = "1fr|a";

    /** The rows per batch of the fixture. */
    private static final int BATCH = 2;

    /** The batches per run of the fixture. */
    private static final int BATCHES_PER_RUN = 2;

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-14T00:00:00Z");

    /** The clock. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneOffset.UTC);

    /** The allowance the budget gives. */
    private final AtomicReference<Allowance> allowance = new AtomicReference<>(Allowance.unlimited());

    /** The queue. */
    private final FakeQueue queue = new FakeQueue();

    /** The recorded reprocess reasons. */
    private final List<String> reasons = new ArrayList<>();

    /** The source, with every row already holding a value. */
    private final FakeSource source = new FakeSource(EnrichmentDefinition.of(NAME, 1)
        .withFields(FakeSource.TITLE)
        .withBatchSize(BATCH)
        .withMaxBatchesPerRun(BATCHES_PER_RUN));

    /** The model, answering rock for every row it is asked about. */
    private final ScriptedAi ai = new ScriptedAi(prompt -> Mono.just(new Answer(List.of(FIRST, SECOND, THIRD, FOURTH)
        .stream()
        .filter(id -> prompt.user().contains("\"id\":\"" + id + "\""))
        .map(id -> new Answer.Tag(id, ROCK))
        .toList())));

    /** The engine. */
    private final EnrichmentEngine engine = new EnrichmentEngine(List.of(source), ai, queue,
        () -> Mono.fromSupplier(allowance::get), CLOCK, new EnrichmentObserver() {

            @Override
            public void items(final String name, final String outcome, final int count) {

                // Not under test.
            }

            @Override
            public void sweep(final String name, final String reason) {

                // Not under test.
            }

            @Override
            public void enqueue(final String name, final String reason) {

                // Not under test.
            }

            @Override
            public void reprocess(final String name, final String reason) {

                reasons.add(name + ":" + reason);
            }
        });

    private static Job job(final String payload) {

        return new Job("1", JobRequest.of(EnrichmentEngine.JOB_KIND, NAME, payload), JobState.RUNNING, 1, null,
            CLOCK.instant(), CLOCK.instant());
    }

    private void rowsHoldingValue(final String... ids) {

        for (final String id: ids) {

            source.row(id, TITLE).storedAlready(id, JAZZ);
        }
    }

    @Test
    @DisplayName("should queue a row that already has a value, which an enqueue skips")
    void shouldQueueRowHoldingCurrentValueWhenItIsReprocessed() {

        rowsHoldingValue(FIRST);

        assertThat(engine.enqueue(NAME, List.of(FIRST)).block().queued()).isZero();

        final ReprocessResult result = engine.reprocess(NAME, ReprocessRequest.ofIds(List.of(FIRST))).block();

        assertThat(result).isEqualTo(new ReprocessResult(ReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null));
        assertThat(queue.accepted()).singleElement().satisfies(queued -> {

            assertThat(queued.kind()).isEqualTo(EnrichmentEngine.JOB_KIND);
            assertThat(queued.payload()).isEqualTo(PAYLOAD_A);
        });
        assertThat(ai.prompts()).isEmpty();
        assertThat(reasons).containsExactly(NAME + ":QUEUED");
    }

    @Test
    @DisplayName("should ask the model again when the queued batch runs and replace the stored value")
    void shouldReplaceTheValueWhenTheReprocessBatchRuns() {

        rowsHoldingValue(FIRST, SECOND);

        engine.run(job(PAYLOAD_AB)).block();

        assertThat(ai.prompts()).hasSize(1);
        assertThat(source.stored()).containsEntry(FIRST, ROCK).containsEntry(SECOND, ROCK);
    }

    @Test
    @DisplayName("should leave a row an owner removed alone unless the request says to include it")
    void shouldLeaveRevertedRowAloneUnlessIncludingReverted() {

        rowsHoldingValue(FIRST, SECOND);
        source.revertedByHand(FIRST);

        final ReprocessResult left = engine.reprocess(NAME, ReprocessRequest.ofIds(List.of(FIRST))).block();

        assertThat(left).isEqualTo(ReprocessResult.nothingToDo(1));
        assertThat(queue.accepted()).isEmpty();

        final ReprocessResult mixed = engine.reprocess(NAME, ReprocessRequest.ofIds(List.of(FIRST, SECOND))).block();

        assertThat(mixed.queued()).isEqualTo(1);
        assertThat(mixed.skippedReverted()).isEqualTo(1);

        final ReprocessResult included
            = engine.reprocess(NAME, ReprocessRequest.ofIds(List.of(FIRST)).includingReverted()).block();

        assertThat(included.queued()).isEqualTo(1);
        assertThat(queue.accepted()).extracting(Job::payload).contains(PAYLOAD_A_REVERTED);
    }

    @Test
    @DisplayName("should not read a reverted row when its batch runs without the explicit flag")
    void shouldNotRedoRevertedRowWhenTheBatchWasQueuedWithoutTheFlag() {

        rowsHoldingValue(FIRST);
        source.revertedByHand(FIRST);

        engine.run(job(PAYLOAD_A)).block();

        assertThat(ai.prompts()).isEmpty();
        assertThat(source.stored()).containsEntry(FIRST, JAZZ);

        engine.run(job(PAYLOAD_A_REVERTED)).block();

        assertThat(source.stored()).containsEntry(FIRST, ROCK);
    }

    @Test
    @DisplayName("should queue one page of all rows within the bound and give the cursor of the next page")
    void shouldQueueBoundedPageOfAllRowsWithTheCursor() {

        rowsHoldingValue(FIRST, SECOND, THIRD, FOURTH, FIFTH);

        final ReprocessResult first = engine.reprocess(NAME, ReprocessRequest.all(null)).block();

        assertThat(first).isEqualTo(new ReprocessResult(ReprocessResult.Reason.QUEUED, 2, PAGE, 0, 0, FOURTH, null));

        final ReprocessResult second = engine.reprocess(NAME, ReprocessRequest.all(FOURTH)).block();

        assertThat(second).isEqualTo(new ReprocessResult(ReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null));
        assertThat(queue.accepted()).extracting(Job::payload).containsExactly(PAYLOAD_AB, "1f|c,d", "1f|e");
    }

    @Test
    @DisplayName("should leave reverted rows out of all rows unless asked, and say when nothing is left")
    void shouldLeaveRevertedRowsOutOfAllRowsUnlessIncludingReverted() {

        rowsHoldingValue(FIRST, SECOND);
        source.revertedByHand(SECOND);

        assertThat(engine.reprocess(NAME, ReprocessRequest.all(null)).block().queued()).isEqualTo(1);
        assertThat(engine.reprocess(NAME, ReprocessRequest.all(null).includingReverted()).block().queued())
            .isEqualTo(2);
        assertThat(engine.reprocess(NAME, ReprocessRequest.all(SECOND)).block())
            .isEqualTo(ReprocessResult.nothingToDo(0));
    }

    @Test
    @DisplayName("should queue nothing and say when the quota opens when the allowance is spent")
    void shouldQueueNothingWhenTheQuotaIsSpent() {

        rowsHoldingValue(FIRST, SECOND);
        allowance.set(Allowance.none(RESUME));

        final ReprocessResult result = engine.reprocess(NAME, ReprocessRequest.all(null)).block();

        assertThat(result)
            .isEqualTo(new ReprocessResult(ReprocessResult.Reason.QUOTA_EXHAUSTED, 0, 0, 0, 2, null, RESUME));
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should defer the rows the quota has no room for and stop the cursor before them")
    void shouldDeferTheRowsBeyondTheAllowance() {

        rowsHoldingValue(FIRST, SECOND, THIRD, FOURTH);
        allowance.set(new Allowance(1, RESUME));

        final ReprocessResult result = engine.reprocess(NAME, ReprocessRequest.all(null)).block();

        assertThat(result.reason()).isEqualTo(ReprocessResult.Reason.QUEUED);
        assertThat(result.queued()).isEqualTo(BATCH);
        assertThat(result.deferred()).isEqualTo(BATCH);
        assertThat(result.nextAfter()).isEqualTo(SECOND);
        assertThat(result.resumeAt()).isEqualTo(RESUME);
        assertThat(queue.accepted()).hasSize(1);
    }

    @Test
    @DisplayName("should queue a repeated reprocess once, apart from a pending batch of the same rows")
    void shouldDeduplicateRepeatedReprocessAndKeepItApartFromPendingBatch() {

        source.row(FIRST, TITLE);

        engine.reprocess(NAME, ReprocessRequest.ofIds(List.of(FIRST))).block();
        engine.reprocess(NAME, ReprocessRequest.ofIds(List.of(FIRST))).block();
        engine.enqueue(NAME, List.of(FIRST)).block();

        assertThat(queue.accepted()).extracting(Job::payload).containsExactly(PAYLOAD_A, "1|a");
    }

    @Test
    @DisplayName("should refuse unknown identifiers, invalid ones, too many and an unknown source")
    void shouldRefuseWithTypedErrorWhenTheRequestCannotBeCarriedOut() {

        rowsHoldingValue(FIRST);

        assertThatThrownBy(() -> engine.reprocess(NAME, ReprocessRequest.ofIds(List.of(GHOST))).block())
            .isInstanceOfSatisfying(EnrichmentRequestException.class, refused -> {

                assertThat(refused.reason()).isEqualTo(EnrichmentRequestException.Reason.UNKNOWN_ID);
                assertThat(refused.ids()).containsExactly(GHOST);
            });
        assertThat(reasonOf(ReprocessRequest.ofIds(List.of(SPACED))))
            .isEqualTo(EnrichmentRequestException.Reason.INVALID_ID);
        assertThat(reasonOf(ReprocessRequest.ofIds(List.of(FIRST, SECOND, THIRD, FOURTH, FIFTH))))
            .isEqualTo(EnrichmentRequestException.Reason.TOO_MANY_IDS);
        assertThat(reasonOf(ReprocessRequest.all(SPACED))).isEqualTo(EnrichmentRequestException.Reason.INVALID_ID);
        assertThatThrownBy(() -> engine.reprocess("nope", ReprocessRequest.all(null)).block()).isInstanceOfSatisfying(
            EnrichmentRequestException.class,
            refused -> assertThat(refused.reason()).isEqualTo(EnrichmentRequestException.Reason.UNKNOWN_SOURCE));
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should refuse a source that does not offer reprocessing and queue nothing")
    void shouldRefuseWhenTheSourceDoesNotOfferReprocessing() {

        source.withoutReprocessing();
        rowsHoldingValue(FIRST);

        assertThat(reasonOf(ReprocessRequest.ofIds(List.of(FIRST))))
            .isEqualTo(EnrichmentRequestException.Reason.NOT_REPROCESSABLE);
        assertThat(queue.accepted()).isEmpty();
        assertThatThrownBy(() -> engine.run(job(PAYLOAD_A)).block()).isInstanceOf(NonRetryableJobException.class);
    }

    @Test
    @DisplayName("should record nothing against the rows of a reprocess batch that was given up")
    void shouldLeaveTheValuesAloneWhenReprocessBatchIsGivenUp() {

        rowsHoldingValue(FIRST);

        engine.giveUp(job(PAYLOAD_A)).block();

        assertThat(source.rejections()).isEmpty();
        assertThat(source.stored()).containsEntry(FIRST, JAZZ);
    }

    @Test
    @DisplayName("should treat a payload with an unknown mode as malformed")
    void shouldRefusePayloadWithUnknownMode() {

        assertThatThrownBy(() -> engine.run(job("1x|a")).block()).isInstanceOf(NonRetryableJobException.class);
    }

    private EnrichmentRequestException.Reason reasonOf(final ReprocessRequest request) {

        try {

            engine.reprocess(NAME, request).block();
        } catch (final EnrichmentRequestException refused) {

            return refused.reason();
        }
        throw new AssertionError("the request was not refused");
    }
}
