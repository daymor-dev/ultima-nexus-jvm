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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.ReactiveTenantScheduledTasks;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DirectoryReactiveTenantScheduledTasks}: a schedule over tenant-scoped rows runs once for every
 * tenant the directory lists, each run carrying its tenant in its context, whichever way the others end.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DirectoryReactiveTenantScheduledTasksTest {

    /** The schedule's name. */
    private static final String SCHEDULE = "invitation-expiry";

    /** One tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** The tenant bound on the calling thread. */
    private static final String CALLER = "caller";

    /** The message part counting the failed tenants. */
    private static final String ONE_OF_TWO = "1 of 2 tenants";

    /** The tenants of a run, in the order they ran. */
    private final List<String> ran = new ArrayList<>();

    /** The tenant bound to the thread. */
    private final BoundTenant thread = new BoundTenant();

    @Test
    void shouldRunTheTaskOnceForEveryListedTenantWithTheTenantInItsContext() {

        // Arrange
        final ReactiveTenantScheduledTasks tasks = tasks(() -> List.of(ACME, GLOBEX));

        // Act and Assert
        StepVerifier.create(ReactorFlow.toFlux(tasks.perTenant(SCHEDULE, this::recording).get())).verifyComplete();

        assertThat(ran).as("each tenant had its run, in the listed order").containsExactly(ACME, GLOBEX);
    }

    @Test
    void shouldBindTheTenantWhileTheRunIsAssembledAndGiveTheThreadBack() {

        // Arrange
        final List<String> assembledAs = new ArrayList<>();
        final ReactiveTenantScheduledTasks tasks = tasks(() -> List.of(ACME, GLOBEX));
        thread.set(CALLER);

        // Act
        StepVerifier.create(ReactorFlow.toFlux(tasks.perTenant(SCHEDULE, () -> {

            assembledAs.add(thread.getCurrentTenantId());
            return recording();
        }).get())).verifyComplete();

        // Assert
        assertThat(assembledAs).containsExactly(ACME, GLOBEX);
        assertThat(thread.getCurrentTenantId()).as("the previous binding is back").isEqualTo(CALLER);
    }

    @Test
    void shouldRunTheNextTenantWhenOneFailsAndReportEveryFailureAfterTheLast() {

        // Arrange
        final IllegalArgumentException boom = new IllegalArgumentException("boom");
        final ReactiveTenantScheduledTasks tasks = tasks(() -> List.of(ACME, GLOBEX));

        // Act
        final Supplier<Flow.Publisher<?>> eachTenant = tasks.perTenant(SCHEDULE, () -> ReactorFlow.toFlow(Mono
            .deferContextual(context -> failingFor(ACME, context.<Object>get(TenantPropagation.CONTEXT_KEY), boom))));

        // Assert
        StepVerifier.create(ReactorFlow.toFlux(eachTenant.get())).expectErrorSatisfies(failure -> {

            assertThat(failure).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(SCHEDULE)
                .hasMessageContaining(ONE_OF_TWO)
                .hasMessageContaining(ACME);
            assertThat(failure.getSuppressed()).containsExactly(boom);
        }).verify();
        assertThat(ran).as("the tenant after the failing one still ran").containsExactly(GLOBEX);
    }

    @Test
    void shouldCountBlankListedTenantAsFailureAndRunTheOthers() {

        // Arrange
        final ReactiveTenantScheduledTasks tasks = tasks(() -> List.of(" ", ACME));

        // Act and Assert
        StepVerifier.create(ReactorFlow.toFlux(tasks.perTenant(SCHEDULE, this::recording).get()))
            .expectErrorSatisfies(failure -> assertThat(failure).hasMessageContaining(ONE_OF_TWO))
            .verify();
        assertThat(ran).containsExactly(ACME);
    }

    @Test
    void shouldReadTheDirectoryOnEveryFiring() {

        // Arrange
        final List<String> listed = new ArrayList<>(List.of(ACME));
        final Supplier<Flow.Publisher<?>> eachTenant
            = tasks(() -> List.copyOf(listed)).perTenant(SCHEDULE, this::recording);

        // Act
        StepVerifier.create(ReactorFlow.toFlux(eachTenant.get())).verifyComplete();
        listed.add(GLOBEX);
        StepVerifier.create(ReactorFlow.toFlux(eachTenant.get())).verifyComplete();

        // Assert
        assertThat(ran).as("a tenant added since the first firing is run by the second")
            .containsExactly(ACME, ACME, GLOBEX);
    }

    @Test
    void shouldRefuseToRegisterWhenTheApplicationDeclaresNoDirectory() {

        // Arrange
        final ReactiveTenantScheduledTasks tasks = new DirectoryReactiveTenantScheduledTasks(thread, null);

        // Act and Assert
        assertThatThrownBy(() -> tasks.perTenant(SCHEDULE, this::recording)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(SCHEDULE)
            .hasMessageContaining("TenantDirectory");
    }

    @Test
    void shouldRefuseEveryScheduleWhenTheReactiveTenancyRuntimeIsNotEnabled() {

        // Arrange
        final ReactiveTenantScheduledTasks unavailable = ReactiveTenantScheduledTasks.unavailable();

        // Act and Assert
        assertThatThrownBy(() -> unavailable.perTenant(SCHEDULE, this::recording))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(SCHEDULE)
            .hasMessageContaining("ultima-nexus.tenancy.enabled");
    }

    private ReactiveTenantScheduledTasks tasks(final TenantDirectory directory) {

        return new DirectoryReactiveTenantScheduledTasks(thread, directory);
    }

    // A run that records the tenant its context names.
    private Flow.Publisher<Void> recording() {

        return ReactorFlow.toFlow(Mono.<Void>deferContextual(context -> {

            ran.add(String.valueOf(context.<Object>get(TenantPropagation.CONTEXT_KEY)));
            return Mono.empty();
        }));
    }

    private Mono<Void> failingFor(final String failing, final Object tenant, final RuntimeException failure) {

        if (failing.equals(tenant)) {

            return Mono.error(failure);
        }
        ran.add(String.valueOf(tenant));
        return Mono.empty();
    }

    /**
     * A tenant holder bound to the test's thread.
     */
    private static final class BoundTenant implements TenantContext {

        /** The bound tenant. */
        private final AtomicReference<@Nullable Object> bound = new AtomicReference<>();

        @Override
        public void set(final Object tenant) {

            bound.set(tenant);
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(bound.get());
        }

        @Override
        public void clear() {

            bound.set(null);
        }
    }
}
