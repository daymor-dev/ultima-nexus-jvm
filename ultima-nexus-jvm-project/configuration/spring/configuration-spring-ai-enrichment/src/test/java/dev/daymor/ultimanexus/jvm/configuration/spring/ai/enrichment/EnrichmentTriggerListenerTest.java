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
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentTrigger;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.Allowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Which entity events enqueue a row, and that a failed enqueue never fails the listener.
 */
@DisplayName("EnrichmentTriggerListener")
class EnrichmentTriggerListenerTest {

    /** A source name nobody declared. */
    private static final String NOBODY = "nobody";

    /** The tenant that writes the row. */
    private static final String ACME = "acme";

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-14T00:00:00Z");

    /** The queue. */
    private final Stubs.Queue queue = new Stubs.Queue();

    /** The allowance of the budget. */
    private Allowance allowance = Allowance.unlimited();

    /** The engine. */
    private final EnrichmentEngine engine = new EnrichmentEngine(List.of(new Stubs.Source()), Stubs.model(), queue,
        () -> Mono.fromSupplier(() -> allowance), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

    /** The listener reacting to the creation of a track. */
    private final EnrichmentTriggerListener listener = new EnrichmentTriggerListener(engine,
        List.of(EnrichmentTrigger.onCreate(Stubs.NAME, Track.class, Track::id)), JobTenants.none());

    @Test
    @DisplayName("should queue the row of a created entity at once")
    void shouldQueueTheRowWhenTheEntityIsCreated() {

        StepVerifier.create(listener.onEntityEvent(new Change<>(new Track(Stubs.ROW), EventType.CREATED)))
            .verifyComplete();

        assertThat(queue.offered()).isEqualTo(1);
    }

    @Test
    @DisplayName("should queue nothing for a change the trigger does not declare, another entity, or no identifier")
    void shouldQueueNothingWhenTheEventDoesNotMatch() {

        StepVerifier.create(listener.onEntityEvent(new Change<>(new Track(Stubs.ROW), EventType.UPDATED)))
            .verifyComplete();
        StepVerifier.create(listener.onEntityEvent(new Change<>(Stubs.ROW, EventType.CREATED))).verifyComplete();
        StepVerifier.create(listener.onEntityEvent(new Change<>(new Track(null), EventType.CREATED))).verifyComplete();

        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should queue nothing for a row that already has a value")
    void shouldQueueNothingWhenTheRowIsAlreadyEnriched() {

        StepVerifier.create(listener.onEntityEvent(new Change<>(new Track(Stubs.ENRICHED), EventType.CREATED)))
            .verifyComplete();

        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should queue nothing and leave the row to the sweep when the quota is exhausted")
    void shouldQueueNothingWhenTheQuotaIsExhausted() {

        allowance = Allowance.none(RESUME);

        StepVerifier.create(listener.onEntityEvent(new Change<>(new Track(Stubs.ROW), EventType.CREATED)))
            .verifyComplete();

        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should complete without error when the row is gone or the enqueue fails, so the write is untouched")
    void shouldCompleteWhenTheEnqueueFails() {

        final EnrichmentEngine broken = new EnrichmentEngine(List.of(new Stubs.Source()), Stubs.model(), queue,
            () -> Mono.error(new IllegalStateException("quota store down")),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        final EnrichmentTriggerListener failing = new EnrichmentTriggerListener(broken,
            List.of(EnrichmentTrigger.onCreate(Stubs.NAME, Track.class, Track::id)), JobTenants.none());

        StepVerifier.create(failing.onEntityEvent(new Change<>(new Track(Stubs.ROW), EventType.CREATED)))
            .verifyComplete();
        StepVerifier.create(listener.onEntityEvent(new Change<>(new Track("ghost"), EventType.CREATED)))
            .verifyComplete();
        StepVerifier.create(listener.onEntityEvent(new Change<>(new Track("not valid"), EventType.CREATED)))
            .verifyComplete();

        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should queue the row under the tenant that wrote it, whichever thread the enqueue runs on")
    void shouldQueueTheRowUnderTheWritersTenantWhenTheEnqueueRunsLater() {

        final WriterTenant writer = new WriterTenant();
        final EnrichmentTriggerListener tenanted = new EnrichmentTriggerListener(engine,
            List.of(EnrichmentTrigger.onCreate(Stubs.NAME, Track.class, Track::id)), JobTenants.of(writer));
        writer.set(ACME);
        final Mono<Void> handled = tenanted.onEntityEvent(new Change<>(new Track(Stubs.ROW), EventType.CREATED));
        writer.clear();

        StepVerifier.create(handled).verifyComplete();

        assertThat(queue.carried()).containsExactly(ACME);
    }

    @Test
    @DisplayName("should queue the row with no tenant when the writer had none")
    void shouldQueueTheRowWithNoTenantWhenTheWriterHadNone() {

        StepVerifier.create(listener.onEntityEvent(new Change<>(new Track(Stubs.ROW), EventType.CREATED)))
            .verifyComplete();

        assertThat(queue.carried()).containsExactly("");
    }

    @Test
    @DisplayName("should refuse to start with a trigger naming a source nobody declared")
    void shouldRefuseTheTriggerWhenItsSourceIsUnknown() {

        final List<EnrichmentTrigger<?>> triggers = List.of(EnrichmentTrigger.onCreate(NOBODY, Track.class, Track::id));

        assertThatThrownBy(() -> new EnrichmentTriggerListener(engine, triggers, JobTenants.none()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(NOBODY);
    }

    /**
     * An entity whose identifier is the row identifier of the stub source.
     *
     * @param id the identifier.
     */
    record Track(@Nullable String id) {}

    /**
     * An entity event.
     *
     * @param <E>    the entity type.
     * @param entity the entity.
     * @param type   the change.
     */
    record Change<E>(E entity, EventType type) implements EntityEvent<E> {}

    /** The writer's thread-confined tenant. */
    private static final class WriterTenant implements TenantContext {

        /** The tenant of each thread. */
        private final ThreadLocal<Object> tenant = new ThreadLocal<>();

        @Override
        public void set(final Object value) {

            tenant.set(value);
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(tenant.get());
        }

        @Override
        public void clear() {

            tenant.remove();
        }
    }
}
