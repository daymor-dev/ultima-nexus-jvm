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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The sweep: batching, the quota allowance, idempotence.
 */
@DisplayName("EnrichmentEngine sweep")
class EnrichmentSweepTest {

    /** The source name. */
    private static final String NAME = "genres";

    /** The batches the fixture rows fill. */
    private static final int BATCHES = 3;

    /** The name of the capped source. */
    private static final String CAPPED = "capped";

    /** The rows of the capped source. */
    private static final int CAPPED_ROWS = 10;

    /** Rows in the fixture. */
    private static final int ROWS = 45;

    /** The batch size of the fixture. */
    private static final int BATCH = 20;

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-04T00:00:00Z");

    /** The clock. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"), ZoneOffset.UTC);

    /** The allowance the budget gives. */
    private final AtomicReference<Allowance> allowance = new AtomicReference<>(Allowance.unlimited());

    /** The queue. */
    private final FakeQueue queue = new FakeQueue();

    /** The source. */
    private final FakeSource source = new FakeSource(
        EnrichmentDefinition.of(NAME, 2).withFields(FakeSource.TITLE).withBatchSize(BATCH).withMaxBatchesPerRun(5));

    /** The model, which a sweep must never call. */
    private final ScriptedAi ai
        = new ScriptedAi(prompt -> Mono.error(new AssertionError("a sweep must not call the model")));

    /** The engine. */
    private final EnrichmentEngine engine
        = new EnrichmentEngine(List.of(source), ai, queue, () -> Mono.fromSupplier(allowance::get), CLOCK);

    private void fill() {

        for (int index = 0; index < ROWS; index++) {

            source.row("t" + index, "Title " + index);
        }
    }

    @Test
    @DisplayName("should queue one job per batch and never call the model")
    void shouldQueueOneJobPerBatchWhenRowsArePending() {

        fill();

        final SweepResult result = engine.sweep(NAME).block();

        assertThat(result.reason()).isEqualTo(SweepResult.Reason.QUEUED);
        assertThat(result.batches()).isEqualTo(BATCHES);
        assertThat(result.items()).isEqualTo(ROWS);
        assertThat(queue.accepted()).extracting(Job::kind).containsOnly(EnrichmentEngine.JOB_KIND);
        assertThat(queue.accepted()).extracting(Job::key).containsOnly(NAME);
        assertThat(ai.prompts()).isEmpty();
    }

    @Test
    @DisplayName("should put identifiers only in the job payload")
    void shouldNotCopyFieldValuesIntoThePayload() {

        fill();

        engine.sweep(NAME).block();

        assertThat(queue.accepted()).extracting(Job::payload).noneMatch(payload -> payload.contains("Title"));
        assertThat(queue.accepted().get(0).payload()).startsWith("2|t0,t1,");
    }

    @Test
    @DisplayName("should queue nothing new when swept again")
    void shouldQueueNothingNewWhenSweptTwice() {

        fill();

        engine.sweep(NAME).block();
        engine.sweep(NAME).block();

        assertThat(queue.accepted()).hasSize(BATCHES);
    }

    @Test
    @DisplayName("should stop at the allowance when it is smaller than the batch limit")
    void shouldStopAtTheAllowanceWhenItIsSmaller() {

        fill();
        allowance.set(new Allowance(2, null));

        final SweepResult result = engine.sweep(NAME).block();

        assertThat(result.batches()).isEqualTo(2);
        assertThat(result.items()).isEqualTo(2 * BATCH);
    }

    @Test
    @DisplayName("should stop and read nothing when the quota is exhausted, then resume once it opens")
    void shouldStopWhenTheQuotaIsExhaustedAndResumeNextRun() {

        fill();
        allowance.set(Allowance.none(RESUME));

        final SweepResult stopped = engine.sweep(NAME).block();

        assertThat(stopped.reason()).isEqualTo(SweepResult.Reason.QUOTA_EXHAUSTED);
        assertThat(stopped.resumeAt()).isEqualTo(RESUME);
        assertThat(queue.accepted()).isEmpty();

        allowance.set(Allowance.unlimited());

        assertThat(engine.sweep(NAME).block().reason()).isEqualTo(SweepResult.Reason.QUEUED);
        assertThat(queue.accepted()).hasSize(BATCHES);
    }

    @Test
    @DisplayName("should cap one run at the declared batches per run")
    void shouldCapTheRunAtTheDeclaredBatches() {

        final FakeSource capped = new FakeSource(
            EnrichmentDefinition.of(CAPPED, 1).withFields(FakeSource.TITLE).withBatchSize(2).withMaxBatchesPerRun(2));

        for (int index = 0; index < CAPPED_ROWS; index++) {

            capped.row("c" + index, "T");
        }

        final EnrichmentEngine small
            = new EnrichmentEngine(List.of(capped), ai, queue, () -> Mono.just(Allowance.unlimited()), CLOCK);

        assertThat(small.sweep(CAPPED).block().batches()).isEqualTo(2);
    }

    @Test
    @DisplayName("should report nothing pending when no row lacks a value")
    void shouldReportNothingPendingWhenNoRowIsMissing() {

        assertThat(engine.sweep(NAME).block()).isEqualTo(SweepResult.nothingPending(NAME));
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should refuse a name no source has")
    void shouldRefuseAnUnknownName() {

        assertThatThrownBy(() -> engine.sweep("unknown").block())
            .isInstanceOfSatisfying(EnrichmentRequestException.class,
                refused -> assertThat(refused.reason()).isEqualTo(EnrichmentRequestException.Reason.UNKNOWN_SOURCE))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should refuse two sources of one name and a source with no declared field")
    void shouldRefuseAnAmbiguousOrOpenDeclaration() {

        final FakeSource twin = new FakeSource(EnrichmentDefinition.of(NAME, 1).withFields(FakeSource.TITLE));
        final FakeSource open = new FakeSource(EnrichmentDefinition.of("open", 1));
        final BatchBudget unlimited = () -> Mono.just(Allowance.unlimited());

        assertThatThrownBy(() -> new EnrichmentEngine(List.of(source, twin), ai, queue, unlimited, CLOCK))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EnrichmentEngine(List.of(open), ai, queue, unlimited, CLOCK))
            .isInstanceOf(IllegalStateException.class);
    }
}
