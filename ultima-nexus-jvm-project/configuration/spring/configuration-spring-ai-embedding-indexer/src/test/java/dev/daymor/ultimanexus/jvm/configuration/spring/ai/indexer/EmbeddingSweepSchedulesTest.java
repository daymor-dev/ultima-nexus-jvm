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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexSweep;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for the tenant each scheduled sweep of {@link EmbeddingSweepSchedules} runs under.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EmbeddingSweepSchedulesTest {

    /** The source name. */
    private static final String NAME = "notes";

    /** A tenant the directory lists. */
    private static final String ACME = "acme";

    /** Another tenant the directory lists. */
    private static final String GLOBEX = "globex";

    /** The tenants the directory lists. */
    private static final TenantDirectory DIRECTORY = () -> List.of(ACME, GLOBEX);

    /** The pause between two sweeps. */
    private static final Duration INTERVAL = Duration.ofMinutes(10);

    /** The engine under schedule. */
    private final EmbeddingIndexer engine = mock(EmbeddingIndexer.class);

    /** The scheduler. */
    private final ScheduledTaskPort port = mock(ScheduledTaskPort.class);

    /** The tenant each sweep's pipeline carried, empty for none. */
    private final List<String> carried = new CopyOnWriteArrayList<>();

    private void givenSource(final EmbeddingDefinition definition) {

        given(engine.names()).willReturn(List.of(NAME));
        given(engine.definition(NAME)).willReturn(Optional.of(definition));
        given(engine.sweep(NAME)).willAnswer(invocation -> Mono.deferContextual(context -> {

            carried.add(context.getOrDefault(TenantPropagation.CONTEXT_KEY, ""));
            return Mono.just(new IndexSweep(NAME, IndexSweep.Reason.NOTHING_PENDING, 0, 0, 0, null));
        }));
    }

    @SuppressWarnings("unchecked")
    private List<Object> runTheRegisteredSweep() {

        final ArgumentCaptor<Supplier<? extends Flow.Publisher<?>>> task = ArgumentCaptor.forClass(Supplier.class);
        then(port).should().registerReactive(any(ScheduleDefinition.class), task.capture());
        return ReactorFlow.toFlux(task.getValue().get()).map(Object.class::cast).collectList().block();
    }

    @Test
    void shouldSweepTenantScopedSourceOncePerListedTenantWhenScheduled() {

        givenSource(EmbeddingDefinition.of(NAME, 1).withTenantScope());

        new EmbeddingSweepSchedules(engine, port, INTERVAL, INTERVAL, DIRECTORY).afterSingletonsInstantiated();
        runTheRegisteredSweep();

        assertThat(carried).containsExactly(ACME, GLOBEX);
    }

    @Test
    void shouldEmitWhatEachSweepDidSoTheRunReportsItWhenScheduled() {

        givenSource(EmbeddingDefinition.of(NAME, 1).withTenantScope());

        new EmbeddingSweepSchedules(engine, port, INTERVAL, INTERVAL, DIRECTORY).afterSingletonsInstantiated();

        assertThat(runTheRegisteredSweep()).hasSize(2)
            .allSatisfy(emitted -> assertThat(emitted).isInstanceOfSatisfying(ScheduleRunDetail.class,
                detail -> assertThat(detail.reason()).isEqualTo(ScheduleRunDetail.Reason.NOTHING_PENDING)));
    }

    @Test
    void shouldSweepSourceThatIsNotTenantScopedOnceWithNoTenantWhenScheduled() {

        givenSource(EmbeddingDefinition.of(NAME, 1));

        new EmbeddingSweepSchedules(engine, port, INTERVAL, INTERVAL, DIRECTORY).afterSingletonsInstantiated();
        runTheRegisteredSweep();

        assertThat(carried).containsExactly("");
    }

    @Test
    void shouldRefuseToStartWhenTenantScopedSourceHasNoDirectory() {

        given(engine.names()).willReturn(List.of(NAME));
        given(engine.definition(NAME)).willReturn(Optional.of(EmbeddingDefinition.of(NAME, 1).withTenantScope()));
        final EmbeddingSweepSchedules schedules = new EmbeddingSweepSchedules(engine, port, INTERVAL, INTERVAL, null);

        assertThatThrownBy(schedules::afterSingletonsInstantiated).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("TenantDirectory");
    }
}
