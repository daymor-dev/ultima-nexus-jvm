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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * How the batch jobs are declared to the job queue, and what an allowance must say.
 */
@DisplayName("EnrichmentJobHandler")
class EnrichmentJobHandlerTest {

    /** The handler. */
    private final EnrichmentJobHandler handler = new EnrichmentJobHandler(
        new EnrichmentEngine(List.of(new FakeSource(EnrichmentDefinition.of("genres", 1).withFields(FakeSource.TITLE))),
            new ScriptedAi(prompt -> Mono.error(new AssertionError("not called"))), new FakeQueue(),
            () -> Mono.just(Allowance.unlimited()), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
        EnrichmentSettings.defaults());

    @Test
    @DisplayName("should collide a batch only with one still waiting or running, so pending-again rows are asked again")
    void shouldDeduplicateWhileActiveWhenDeclaringTheKind() {

        final JobDefinition definition = handler.definition();

        assertThat(definition.kind()).isEqualTo(EnrichmentEngine.JOB_KIND);
        assertThat(definition.dedupeScope()).isEqualTo(JobDedupeScope.WHILE_ACTIVE);
    }

    @Test
    @DisplayName("should run the batches of one source one at a time, oldest first")
    void shouldQueueTheBatchesOfOneSourceWhenDeclaringTheKind() {

        assertThat(handler.definition().keyPolicy()).isEqualTo(JobKeyPolicy.QUEUE);
        assertThat(handler.definition().concurrency()).isEqualTo(1);
    }

    @Test
    @DisplayName("should refuse a spent allowance that does not say when the quota opens again")
    void shouldRefuseSpentAllowanceWhenItHasNoResumeInstant() {

        assertThatThrownBy(() -> new Allowance(0, null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(Allowance.none(Instant.EPOCH).resumeAt()).isEqualTo(Instant.EPOCH);
    }
}
