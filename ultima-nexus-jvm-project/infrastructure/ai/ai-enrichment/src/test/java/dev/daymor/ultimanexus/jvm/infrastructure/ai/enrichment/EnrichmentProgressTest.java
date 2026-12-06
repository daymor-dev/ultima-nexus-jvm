/*
 * Copyright (C) 2025 daymor.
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
import java.util.Collection;
import java.util.List;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The progress of an enrichment run is read from the job queue: the batches queued since the run started, counted by
 * state, for the tenant the pipeline carries.
 */
@DisplayName("EnrichmentEngine progress")
class EnrichmentProgressTest {

    /** The source name. */
    private static final String NAME = "genres";

    /** The source whose rows belong to a tenant. */
    private static final String NOTES = "note-tags";

    /** When the run started. */
    private static final Instant START = Instant.parse("2026-11-18T10:00:00Z");

    /** The rows of a batch with two identifiers. */
    private static final int TWO_ROWS = 2;

    /** The payload of a batch of two rows. */
    private static final String PAIR = "1|a,b";

    /** The clock. */
    private static final Clock CLOCK = Clock.fixed(START, ZoneOffset.UTC);

    /** The jobs the queue holds. */
    private final List<Job> jobs = new ArrayList<>();

    /** A queue that lists the jobs it holds and records nothing else. */
    private final ReactiveJobQueuePort queue = new ReactiveJobQueuePort() {

        @Override
        public Flow.Publisher<Job> enqueue(final JobRequest request) {

            return ReactorFlow.toFlow(Mono.error(new AssertionError("nothing is queued")));
        }

        @Override
        public Flow.Publisher<Job> jobs(final String kind, final String key) {

            return ReactorFlow.toFlow(Flux.fromIterable(jobs).filter(job -> job.key().equals(key)));
        }

        @Override
        public Flow.Publisher<Job> latest(final String kind, final Collection<String> keys) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> find(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> retry(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> cancel(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }
    };

    /** The engine, with a plain source and a tenant-scoped one. */
    private final EnrichmentEngine engine = new EnrichmentEngine(
        List.of(new FakeSource(EnrichmentDefinition.of(NAME, 1).withFields(FakeSource.TITLE)),
            new FakeSource(EnrichmentDefinition.of(NOTES, 1).withFields(FakeSource.TITLE).withTenantScope())),
        new ScriptedAi(prompt -> Mono.error(new AssertionError("no model call expected"))), queue,
        () -> Mono.just(Allowance.unlimited()), CLOCK);

    private void batch(final String source, final JobState state, final int attempts, final String payload) {

        jobs.add(new Job("j" + jobs.size(), JobRequest.of(EnrichmentEngine.JOB_KIND, source, payload), state, attempts,
            null, START.plusSeconds(TWO_ROWS), START.plusSeconds(1)));
    }

    private RunProgress progress(final String source, final int batches) {

        return engine.progress(new RunHandle(RunHandle.ENRICHMENT, source, START, batches)).block();
    }

    @Test
    @DisplayName("should report queued batches as queued, with the rows they carry")
    void shouldReportQueued() {

        batch(NAME, JobState.PENDING, 0, PAIR);
        batch(NAME, JobState.PENDING, 0, "1|c");

        final RunProgress progress = progress(NAME, TWO_ROWS);

        assertThat(progress.state()).isEqualTo(RunState.QUEUED);
        assertThat(progress.batches().planned()).isEqualTo(TWO_ROWS);
        assertThat(progress.rows().planned()).isEqualTo(TWO_ROWS + 1);
    }

    @Test
    @DisplayName("should report a run with one batch done and one waiting as running")
    void shouldReportRunning() {

        batch(NAME, JobState.SUCCEEDED, 1, PAIR);
        batch(NAME, JobState.PENDING, 0, "1|c");

        final RunProgress progress = progress(NAME, TWO_ROWS);

        assertThat(progress.state()).isEqualTo(RunState.RUNNING);
        assertThat(progress.rows().done()).isEqualTo(TWO_ROWS);
    }

    @Test
    @DisplayName("should report done when every batch succeeded and failed when one was given up")
    void shouldReportDoneAndFailed() {

        batch(NAME, JobState.SUCCEEDED, 1, "1|a");
        assertThat(progress(NAME, 1).state()).isEqualTo(RunState.DONE);

        batch(NAME, JobState.FAILED, TWO_ROWS, "1|b");
        assertThat(progress(NAME, TWO_ROWS).state()).isEqualTo(RunState.FAILED);
    }

    @Test
    @DisplayName("should count a malformed payload as no rows and read nothing for a run that queued nothing")
    void shouldCountMalformedPayloadAsNoRowsAndReadNothingForEmptyRun() {

        batch(NAME, JobState.PENDING, 0, "garbage");

        assertThat(progress(NAME, 1).rows().planned()).isZero();
        assertThat(progress(NAME, 0).state()).isEqualTo(RunState.NOT_NEEDED);
    }

    @Test
    @DisplayName("should refuse to follow a tenant-scoped source with no tenant and follow it with one")
    void shouldRequireTenantOfTenantScopedSource() {

        batch(NOTES, JobState.PENDING, 0, "1|n1");
        final RunHandle handle = new RunHandle(RunHandle.ENRICHMENT, NOTES, START, 1);

        assertThatThrownBy(() -> engine.progress(handle).block()).isInstanceOf(TenantRequiredException.class);
        assertThat(
            engine.progress(handle).contextWrite(Context.of(TenantPropagation.CONTEXT_KEY, "acme")).block().state())
            .isEqualTo(RunState.QUEUED);
    }

    @Test
    @DisplayName("should refuse a source that is not declared")
    void shouldRefuseUnknownSource() {

        assertThatThrownBy(() -> progress("ghost", 1)).isInstanceOf(EnrichmentRequestException.class);
    }
}
