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
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the tenant a tenant-scoped source of the {@link EnrichmentEngine} is swept, enqueued and run under.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EnrichmentTenancyTest {

    /** The source name. */
    private static final String NAME = "note-tags";

    /** The tenant the pipeline carries. */
    private static final String ACME = "acme";

    /** The title of the row. */
    private static final String TITLE = "First note";

    /** The clock. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"), ZoneOffset.UTC);

    /** The queue. */
    private final FakeQueue queue = new FakeQueue();

    /** The tenant-scoped source. */
    private final FakeSource source
        = new FakeSource(EnrichmentDefinition.of(NAME, 1).withFields(FakeSource.TITLE).withTenantScope());

    /** The model, which nothing here may call. */
    private final ScriptedAi ai = new ScriptedAi(prompt -> Mono.error(new AssertionError("no model call expected")));

    /** The engine. */
    private final EnrichmentEngine engine
        = new EnrichmentEngine(List.of(source), ai, queue, () -> Mono.just(Allowance.unlimited()), CLOCK);

    private static Context carryingAcme(final Context context) {

        return context.put(TenantPropagation.CONTEXT_KEY, ACME);
    }

    @Test
    @DisplayName("should refuse to sweep a tenant-scoped source with no tenant, reading nothing")
    void shouldRefuseTheSweepWhenNoTenantIsCarried() {

        source.row("n1", TITLE);

        assertThatThrownBy(() -> engine.sweep(NAME).block()).isInstanceOf(TenantRequiredException.class);
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should refuse to enqueue rows of a tenant-scoped source with no tenant")
    void shouldRefuseTheEnqueueWhenNoTenantIsCarried() {

        source.row("n1", TITLE);

        assertThatThrownBy(() -> engine.enqueue(NAME, List.of("n1")).block())
            .isInstanceOf(TenantRequiredException.class);
        assertThat(queue.accepted()).isEmpty();
    }

    @Test
    @DisplayName("should sweep a tenant-scoped source under the tenant the pipeline carries")
    void shouldSweepWhenTenantIsCarried() {

        source.row("n1", TITLE);

        final SweepResult result = engine.sweep(NAME).contextWrite(EnrichmentTenancyTest::carryingAcme).block();

        assertThat(result.reason()).isEqualTo(SweepResult.Reason.QUEUED);
        assertThat(queue.accepted()).hasSize(1);
    }

    @Test
    @DisplayName("should never run a batch of a tenant-scoped source that was queued with no tenant")
    void shouldRefuseBatchQueuedWithNoTenant() {

        final Job orphan = new Job("1", JobRequest.of(EnrichmentEngine.JOB_KIND, NAME, "1|n1"), JobState.RUNNING, 1,
            null, CLOCK.instant(), CLOCK.instant());

        assertThatThrownBy(() -> engine.run(orphan).block()).isInstanceOf(NonRetryableJobException.class);
        assertThat(ai.prompts()).isEmpty();
    }
}
