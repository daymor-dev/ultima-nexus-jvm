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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Following a run of the indexer: the state, batches and rows of the jobs it queued.
 */
@DisplayName("EmbeddingIndexer progress")
class IndexProgressTest {

    /** The rows per batch. */
    private static final int BATCH = 2;

    /** The rows queued: two batches of two and one. */
    private static final int ROWS = 5;

    /** The batches those rows make. */
    private static final int BATCHES = 3;

    /** The start of the run: the fake queue enqueues at the epoch. */
    private static final Instant START = Instant.EPOCH;

    /** When the fake workers finished. */
    private static final Instant FINISHED = Instant.parse("1970-01-01T00:00:30Z");

    /** The collection of the tenant-scoped tests. */
    private static final String TENANT = "acme";

    /** The fixture over a collection with two rows per batch. */
    private final Fixture fixture = new Fixture(Fixture.definition(BATCH));

    private Fixture queued() {

        for (int row = 0; row < ROWS; row++) {

            fixture.source().put("r" + row, "v1", "text " + row);
        }
        fixture.sweep();
        return fixture;
    }

    private RunProgress progress() {

        return fixture.indexer().progress(new RunHandle(RunHandle.EMBEDDING, Fixture.NAME, START, BATCHES)).block();
    }

    @Test
    @DisplayName("should say queued while no batch has started, with every row planned")
    void shouldBeQueuedWhileNoBatchHasStarted() {

        queued();

        final RunProgress progress = progress();

        assertThat(progress.state()).isEqualTo(RunState.QUEUED);
        assertThat(progress.batches().planned()).isEqualTo(BATCHES);
        assertThat(progress.rows().planned()).isEqualTo(ROWS);
        assertThat(progress.finishedAt()).isNull();
    }

    @Test
    @DisplayName("should say running once one batch ran and count its rows as done")
    void shouldBeRunningWhenOneBatchIsDone() {

        queued();
        fixture.queue().set("0", JobState.SUCCEEDED, 1);

        final RunProgress progress = progress();

        assertThat(progress.state()).isEqualTo(RunState.RUNNING);
        assertThat(progress.batches().done()).isEqualTo(1);
        assertThat(progress.rows().done()).isEqualTo(BATCH);
    }

    @Test
    @DisplayName("should say done with the finish time when every batch succeeded")
    void shouldBeDoneWhenEveryBatchSucceeded() {

        queued();
        fixture.queue().setAll(JobState.SUCCEEDED, FINISHED);

        final RunProgress progress = progress();

        assertThat(progress.state()).isEqualTo(RunState.DONE);
        assertThat(progress.rows().done()).isEqualTo(ROWS);
        assertThat(progress.finishedAt()).isEqualTo(FINISHED);
    }

    @Test
    @DisplayName("should say failed when a batch was given up")
    void shouldBeFailedWhenBatchWasGivenUp() {

        queued();
        fixture.queue().setAll(JobState.SUCCEEDED, FINISHED);
        fixture.queue().set("1", JobState.FAILED, BATCH);

        final RunProgress progress = progress();

        assertThat(progress.state()).isEqualTo(RunState.FAILED);
        assertThat(progress.batches().failed()).isEqualTo(1);
        assertThat(progress.rows().failed()).isEqualTo(BATCH);
    }

    @Test
    @DisplayName("should say not needed without reading the queue when the run queued nothing")
    void shouldBeNotNeededWhenTheRunQueuedNothing() {

        queued();

        final RunProgress progress
            = fixture.indexer().progress(new RunHandle(RunHandle.EMBEDDING, Fixture.NAME, START, 0)).block();

        assertThat(progress.state()).isEqualTo(RunState.NOT_NEEDED);
    }

    @Test
    @DisplayName("should count no rows for a payload that cannot be read")
    void shouldCountNoRowsForPayloadThatCannotBeRead() {

        ReactorFlow.toMono(fixture.queue().enqueue(JobRequest.of(EmbeddingIndexer.JOB_KIND, Fixture.NAME, "garbage")))
            .block();

        assertThat(progress().rows().planned()).isZero();
    }

    @Test
    @DisplayName("should refuse a collection that is not registered")
    void shouldRefuseUnknownCollection() {

        assertThatThrownBy(
            () -> fixture.indexer().progress(new RunHandle(RunHandle.EMBEDDING, "other", START, 1)).block())
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should need a tenant to follow a run of a tenant-scoped collection")
    void shouldNeedTenantForTenantScopedCollection() {

        final Fixture scoped = new Fixture(EmbeddingDefinition.of(Fixture.NAME, 1).withTenantScope());
        final RunHandle handle = new RunHandle(RunHandle.EMBEDDING, Fixture.NAME, START, 1);

        assertThatThrownBy(() -> scoped.indexer().progress(handle).block()).isInstanceOf(TenantRequiredException.class);
        assertThat(scoped.indexer()
            .progress(handle)
            .contextWrite(Context.of(TenantPropagation.CONTEXT_KEY, TENANT))
            .block()
            .state()).isEqualTo(RunState.NOT_NEEDED);
    }
}
