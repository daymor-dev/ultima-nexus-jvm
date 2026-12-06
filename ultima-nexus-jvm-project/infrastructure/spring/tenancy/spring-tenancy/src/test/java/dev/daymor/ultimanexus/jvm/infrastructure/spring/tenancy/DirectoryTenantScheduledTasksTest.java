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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DirectoryTenantScheduledTasks}: a scheduled task over tenant-scoped rows runs once per listed
 * tenant with that tenant bound, one tenant's failure does not stop the others, and each run is observed per tenant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DirectoryTenantScheduledTasksTest {

    /** The schedule every task is registered under. */
    private static final String SCHEDULE = "invitation-expiry";

    /** The first listed tenant. */
    private static final String ACME = "acme";

    /** The second listed tenant. */
    private static final String GLOBEX = "globex";

    /** A tenant the thread holds before a firing. */
    private static final String CALLER = "caller";

    /** How a firing names one failed tenant out of two. */
    private static final String ONE_OF_TWO = "1 of 2 tenants";

    /** The tenants listed by default. */
    private static final TenantDirectory BOTH = () -> List.of(ACME, GLOBEX);

    /** The thread-confined tenant seam. */
    private final ThreadLocalTenantContext tenantContext = new ThreadLocalTenantContext();

    /** The logging context the tenant is bound into. */
    private final RecordingLoggingContext loggingContext = new RecordingLoggingContext();

    /** The observations each test records. */
    private final List<Observation.Context> observed = new ArrayList<>();

    @Test
    void shouldRunTheTaskOncePerListedTenantWithThatTenantBoundWhenTheScheduleFires() {

        // Arrange
        final List<@Nullable String> seen = new ArrayList<>();
        final Runnable task = tasks(BOTH).perTenant(SCHEDULE, () -> seen.add(tenantContext.getCurrentTenantId()));

        // Act
        task.run();

        // Assert
        assertThat(seen).containsExactly(ACME, GLOBEX);
        assertThat(tenantContext.getCurrentTenant()).as("no tenant is left bound after the firing").isEmpty();
    }

    @Test
    void shouldPutBackTheTenantTheThreadHeldBeforeWhenTheFiringEnds() {

        // Arrange
        tenantContext.set(CALLER);
        loggingContext.bind(CorrelationKeys.TENANT_ID, CALLER);
        final Runnable task = tasks(BOTH).perTenant(SCHEDULE, () -> {

            // nothing to do
        });

        // Act
        task.run();

        // Assert
        assertThat(tenantContext.getCurrentTenantId()).isEqualTo(CALLER);
        assertThat(loggingContext.get(CorrelationKeys.TENANT_ID)).isEqualTo(CALLER);
    }

    @Test
    void shouldBindEachTenantIntoTheLoggingContextWhenItsRunLogs() {

        // Arrange
        final List<@Nullable String> logged = new ArrayList<>();
        final Runnable task
            = tasks(BOTH).perTenant(SCHEDULE, () -> logged.add(loggingContext.get(CorrelationKeys.TENANT_ID)));

        // Act
        task.run();

        // Assert
        assertThat(logged).containsExactly(ACME, GLOBEX);
        assertThat(loggingContext.get(CorrelationKeys.TENANT_ID)).isNull();
    }

    @Test
    void shouldRunTheRemainingTenantsAndFailTheFiringWhenOneTenantFails() {

        // Arrange
        final List<String> ran = new ArrayList<>();
        final TenantRequiredException refused = new TenantRequiredException();
        final Runnable task = tasks(BOTH).perTenant(SCHEDULE, () -> {

            final String tenant = tenantContext.requireTenantId();

            if (ACME.equals(tenant)) {

                throw refused;
            }
            ran.add(tenant);
        });

        // Act and Assert
        assertThatThrownBy(task::run).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(SCHEDULE)
            .hasMessageContaining(ONE_OF_TWO)
            .hasMessageContaining(ACME)
            .satisfies(failure -> assertThat(failure.getSuppressed()).containsExactly(refused));
        assertThat(ran).as("the tenant after the failing one still ran").containsExactly(GLOBEX);
        assertThat(tenantContext.getCurrentTenant()).isEmpty();
    }

    @Test
    void shouldObserveEveryTenantRunTaggedWithTheScheduleAndTheTenantWhenTheScheduleFires() {

        // Arrange
        final IllegalStateException broken = new IllegalStateException("broken");
        final Runnable task = tasks(BOTH).perTenant(SCHEDULE, () -> {

            if (GLOBEX.equals(tenantContext.getCurrentTenantId())) {

                throw broken;
            }
        });

        // Act
        assertThatThrownBy(task::run).isInstanceOf(IllegalStateException.class);

        // Assert
        assertThat(observed).hasSize(2);
        assertThat(observed.getFirst().getName()).isEqualTo(DirectoryTenantScheduledTasks.OBSERVATION);
        assertThat(observed.getFirst().getLowCardinalityKeyValues()).contains(
            KeyValue.of(DirectoryTenantScheduledTasks.SCHEDULE_KEY, SCHEDULE),
            KeyValue.of(DirectoryTenantScheduledTasks.TENANT_KEY, ACME));
        assertThat(observed.getFirst().getError()).isNull();
        assertThat(observed.get(1).getLowCardinalityKeyValues())
            .contains(KeyValue.of(DirectoryTenantScheduledTasks.TENANT_KEY, GLOBEX));
        assertThat(observed.get(1).getError()).isSameAs(broken);
    }

    @Test
    void shouldKeepTheRunsTenantTagWhenTheTenantObservationFilterMapsTheStoppedObservation() {

        // Arrange
        tenantContext.set(CALLER);
        final ObservationRegistry registry = ObservationRegistry.create();
        registry.observationConfig()
            .observationHandler(new Recorder(observed))
            .observationFilter(new TenantObservationFilter(tenantContext));
        final Runnable task = new DirectoryTenantScheduledTasks(tenantContext, BOTH, loggingContext, registry)
            .perTenant(SCHEDULE, () -> {

                // nothing to do
            });

        // Act
        task.run();

        // Assert
        assertThat(observed)
            .extracting(
                context -> context.getLowCardinalityKeyValue(DirectoryTenantScheduledTasks.TENANT_KEY).getValue())
            .containsExactly(ACME, GLOBEX);
    }

    @Test
    void shouldReadTheDirectoryOnEveryFiringWhenTheApplicationAddsTenants() {

        // Arrange
        final AtomicReference<List<String>> listed = new AtomicReference<>(List.of(ACME));
        final List<@Nullable String> seen = new ArrayList<>();
        final Runnable task
            = tasks(listed::get).perTenant(SCHEDULE, () -> seen.add(tenantContext.getCurrentTenantId()));
        task.run();
        listed.set(List.of(ACME, GLOBEX));

        // Act
        task.run();

        // Assert
        assertThat(seen).containsExactly(ACME, ACME, GLOBEX);
    }

    @Test
    void shouldRunEachTenantOnceWhenTheDirectoryRepeatsIt() {

        // Arrange
        final List<@Nullable String> seen = new ArrayList<>();
        final Runnable task = tasks(() -> List.of(ACME, GLOBEX, ACME)).perTenant(SCHEDULE,
            () -> seen.add(tenantContext.getCurrentTenantId()));

        // Act
        task.run();

        // Assert
        assertThat(seen).containsExactly(ACME, GLOBEX);
    }

    @Test
    void shouldNeverRunTheTaskUnboundWhenTheDirectoryListsBlankTenant() {

        // Arrange
        final List<@Nullable String> seen = new ArrayList<>();
        final Runnable task
            = tasks(() -> List.of(" ", GLOBEX)).perTenant(SCHEDULE, () -> seen.add(tenantContext.getCurrentTenantId()));

        // Act and Assert
        assertThatThrownBy(task::run).isInstanceOf(IllegalStateException.class).hasMessageContaining(ONE_OF_TWO);
        assertThat(seen).containsExactly(GLOBEX);
    }

    @Test
    void shouldRunNothingWhenTheDirectoryListsNoTenant() {

        // Arrange
        final List<@Nullable String> seen = new ArrayList<>();
        final Runnable task = tasks(List::of).perTenant(SCHEDULE, () -> seen.add(tenantContext.getCurrentTenantId()));

        // Act
        task.run();

        // Assert
        assertThat(seen).isEmpty();
        assertThat(observed).isEmpty();
    }

    @Test
    void shouldRefuseToRegisterTheTaskNamingTheScheduleWhenNoDirectoryListsTheTenants() {

        // Arrange
        final DirectoryTenantScheduledTasks tasks
            = new DirectoryTenantScheduledTasks(tenantContext, null, loggingContext, ObservationRegistry.NOOP);

        // Act and Assert
        assertThatThrownBy(() -> tasks.perTenant(SCHEDULE, () -> {

            // never registered
        })).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(SCHEDULE)
            .hasMessageContaining("TenantDirectory");
    }

    @Test
    void shouldRunWithoutLoggingContextWhenTheApplicationHasNone() {

        // Arrange
        final Map<String, String> seen = new LinkedHashMap<>();
        final DirectoryTenantScheduledTasks tasks
            = new DirectoryTenantScheduledTasks(tenantContext, BOTH, null, ObservationRegistry.NOOP);
        final Runnable task = tasks.perTenant(SCHEDULE, () -> seen.put(tenantContext.requireTenantId(), SCHEDULE));

        // Act
        task.run();

        // Assert
        assertThat(seen).containsOnlyKeys(ACME, GLOBEX);
    }

    private DirectoryTenantScheduledTasks tasks(final TenantDirectory directory) {

        final ObservationRegistry registry = ObservationRegistry.create();

        registry.observationConfig().observationHandler(new Recorder(observed));
        return new DirectoryTenantScheduledTasks(tenantContext, directory, loggingContext, registry);
    }

    /**
     * Records every observation that stops.
     *
     * @param stopped the stopped observations, in order.
     */
    private record Recorder(List<Observation.Context> stopped) implements ObservationHandler<Observation.Context> {

        @Override
        public void onStop(final Observation.Context context) {

            stopped.add(context);
        }

        @Override
        public boolean supportsContext(final Observation.Context context) {

            return true;
        }
    }
}
