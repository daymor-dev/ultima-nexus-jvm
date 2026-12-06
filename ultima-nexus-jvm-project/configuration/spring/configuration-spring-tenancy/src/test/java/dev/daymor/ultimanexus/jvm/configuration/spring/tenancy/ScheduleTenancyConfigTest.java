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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.ReactiveTenantScheduledTasks;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantScheduledTasks;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Boot-context test proving the tenancy runtime wires the per-tenant runner of scheduled tasks: it runs a task once
 * per tenant the application's directory lists, and refuses a task when the application lists none.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleTenancyConfigTest {

    /** The directory bean every refusal names. */
    private static final String DIRECTORY = "TenantDirectory";

    /** Property enabling the tenancy auto-config. */
    private static final String ENABLED = "ultima-nexus.tenancy.enabled=true";

    /** The schedule a per-tenant task is registered under. */
    private static final String SCHEDULE = "invitation-expiry";

    /** The first listed tenant. */
    private static final String ACME = "acme";

    /** The second listed tenant. */
    private static final String GLOBEX = "globex";

    /** Boot-context runner pre-loaded with the tenancy auto-config and a logging context. */
    private final WebApplicationContextRunner runner
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withBean(LoggingContext.class, NoOpLoggingContext::new);

    @Test
    void shouldRunTenantScopedScheduleOncePerListedTenantWhenTheApplicationDeclaresDirectory() {

        runner.withPropertyValues(ENABLED)
            .withBean(TenantDirectory.class, () -> () -> List.of(ACME, GLOBEX))
            .run(context -> {

                final TenantContext tenantContext = context.getBean(TenantContext.class);
                final List<String> seen = new ArrayList<>();

                context.getBean(TenantScheduledTasks.class)
                    .perTenant(SCHEDULE, () -> seen.add(tenantContext.requireTenantId()))
                    .run();

                assertThat(seen).containsExactly(ACME, GLOBEX);
            });
    }

    @Test
    void shouldRunReactiveTenantScopedScheduleOncePerListedTenantWithTheTenantInItsContext() {

        runner.withPropertyValues(ENABLED)
            .withBean(TenantDirectory.class, () -> () -> List.of(ACME, GLOBEX))
            .run(context -> {

                final List<String> seen = new ArrayList<>();
                final Supplier<Flow.Publisher<?>> eachTenant
                    = context.getBean(ReactiveTenantScheduledTasks.class).perTenant(SCHEDULE, () -> {

                        return ReactorFlow.toFlow(Mono.<Void>deferContextual(pipeline -> {

                            seen.add(String.valueOf(pipeline.<Object>get(TenantPropagation.CONTEXT_KEY)));
                            return Mono.empty();
                        }));
                    });

                ReactorFlow.toFlux(eachTenant.get()).blockLast();

                assertThat(seen).containsExactly(ACME, GLOBEX);
            });
    }

    @Test
    void shouldRefuseToRegisterReactiveTenantScopedScheduleWhenTheApplicationListsNoTenants() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThatThrownBy(() -> context.getBean(ReactiveTenantScheduledTasks.class)
                .perTenant(SCHEDULE, () -> ReactorFlow.toFlow(Mono.empty()))).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(SCHEDULE)
                .hasMessageContaining(DIRECTORY));
    }

    @Test
    void shouldRefuseToRegisterTenantScopedScheduleWhenTheApplicationListsNoTenants() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThatThrownBy(
                () -> context.getBean(TenantScheduledTasks.class).perTenant(SCHEDULE, () -> {

                    // never registered
                })).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(SCHEDULE)
                .hasMessageContaining(DIRECTORY));
    }

    @Test
    void shouldRunWorkAsEachListedTenantForTheReconciliationAndTheJobQueues() {

        runner.withPropertyValues(ENABLED)
            .withBean(TenantDirectory.class, () -> () -> List.of(ACME, GLOBEX))
            .run(context -> {

                final TenantContext tenantContext = context.getBean(TenantContext.class);
                final TenantRuns runs = context.getBean(TenantRuns.class);
                final List<String> seen = new ArrayList<>();

                runs.tenants().forEach(tenant -> runs.within(tenant, () -> seen.add(tenantContext.requireTenantId())));

                assertThat(seen).containsExactly(ACME, GLOBEX);
                assertThat(tenantContext.getCurrentTenant()).isEmpty();
            });
    }

    @Test
    void shouldOfferNoTenantRunsWhenTheApplicationListsNoTenants() {

        runner.withPropertyValues(ENABLED).run(context -> assertThat(context).doesNotHaveBean(TenantRuns.class));
    }

    @Test
    void shouldNotWireTheRunnerWhenTenancyIsDisabled() {

        runner.run(context -> assertThat(context).doesNotHaveBean(TenantScheduledTasks.class)
            .doesNotHaveBean(ReactiveTenantScheduledTasks.class));
    }
}
