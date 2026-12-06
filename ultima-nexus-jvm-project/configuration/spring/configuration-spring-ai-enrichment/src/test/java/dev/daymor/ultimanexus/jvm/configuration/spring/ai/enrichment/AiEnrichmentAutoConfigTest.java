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

import java.time.Instant;
import java.util.List;
import java.util.function.Function;

import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnqueueResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentTrigger;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReactiveEnrichmentQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReactiveEnrichmentReprocessPort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.configuration.spring.job.JobSupportAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.job.r2dbc.R2dbcJobAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.BatchBudget;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentJobHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelQuota;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaStatus;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * What is wired, and what is not, for each combination of settings.
 */
@DisplayName("AiEnrichmentAutoConfig")
class AiEnrichmentAutoConfigTest {

    /** The switch. */
    private static final String ENABLED = "ultima-nexus.ai.enrichment.enabled=true";

    /** The bean name of a declared trigger. */
    private static final String TRIGGER = "trigger";

    /** The requests the model has left. */
    private static final int REMAINING = 50;

    /** The requests the sweep keeps for interactive use. */
    private static final int RESERVE = 20;

    /** The role of the route. */
    private static final String ROLE = "ultima-nexus.ai.enrichment.admin.role=OPERATOR";

    /** A context with the three beans the wiring needs. */
    private final ApplicationContextRunner base
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEnrichmentAutoConfig.class))
            .withBean(Stubs.Source.class, Stubs.Source::new)
            .withBean(ReactiveAiStructuredPort.class, Stubs::model)
            .withBean(ReactiveJobQueuePort.class, Stubs.Queue::new);

    /** The same on the reactive web stack. */
    private final ReactiveWebApplicationContextRunner web = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(AiEnrichmentAutoConfig.class))
        .withBean(Stubs.Source.class, Stubs.Source::new)
        .withBean(ReactiveAiStructuredPort.class, Stubs::model)
        .withBean(ReactiveJobQueuePort.class, Stubs.Queue::new);

    /** The same on the servlet web stack. */
    private final WebApplicationContextRunner servlet
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEnrichmentAutoConfig.class))
            .withBean(Stubs.Source.class, Stubs.Source::new)
            .withBean(ReactiveAiStructuredPort.class, Stubs::model)
            .withBean(ReactiveJobQueuePort.class, Stubs.Queue::new);

    @Test
    @DisplayName("should start when the job queue needs the handlers, as the R2DBC queue does, instead of a cycle")
    void shouldStartWhenTheJobQueueResolvesTheHandlersEagerly() {

        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEnrichmentAutoConfig.class))
            .withUserConfiguration(QueueNeedingHandlers.class)
            .withBean(Stubs.Source.class, Stubs.Source::new)
            .withBean(ReactiveAiStructuredPort.class, Stubs::model)
            .withPropertyValues(ENABLED)
            .run(context -> {

                assertThat(context).hasNotFailed().hasSingleBean(EnrichmentJobHandler.class);
                assertThat(context.getBean(EnrichmentEngine.class).sweep(Stubs.NAME).block().batches()).isEqualTo(1);
            });
    }

    @Test
    @DisplayName("should start the R2DBC job queue with its own handler when the application declares no handler")
    void shouldStartTheR2dbcJobQueueWhenTheEnrichmentHandlerIsTheOnlyHandler() {

        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JobSupportAutoConfig.class, R2dbcJobAutoConfig.class,
                AiEnrichmentAutoConfig.class))
            .withBean(ConnectionFactory.class, () -> mock(ConnectionFactory.class))
            .withBean(Stubs.Source.class, Stubs.Source::new)
            .withBean(ReactiveAiStructuredPort.class, Stubs::model)
            .withPropertyValues(ENABLED, "ultima-nexus.job.initialize-schema=false",
                "ultima-nexus.job.worker.enabled=false")
            .run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(ReactiveJobQueuePort.class)
                .hasSingleBean(EnrichmentEngine.class)
                .hasSingleBean(EnrichmentJobHandler.class));
    }

    @Test
    @DisplayName("should be ordered after the reactive AI port and the quota, and before the job queue")
    void shouldBeOrderedBeforeTheJobQueueItsHandlerStarts() {

        final AutoConfiguration order = AiEnrichmentAutoConfig.class.getAnnotation(AutoConfiguration.class);

        // The reactive structured port is registered by AiReactiveAutoConfig from the blocking ports; a
        // @ConditionalOnBean on it only sees it when this one runs later.
        assertThat(order.afterName())
            .contains("dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiAutoConfig",
                "dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiReactiveAutoConfig",
                "dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota.AiQuotaAutoConfig")
            .doesNotContain(R2dbcJobAutoConfig.class.getName());
        assertThat(order.beforeName()).contains(R2dbcJobAutoConfig.class.getName());
    }

    @Test
    @DisplayName("should wire nothing unless enabled")
    void shouldWireNothingWhenNotEnabled() {

        base.run(context -> assertThat(context).doesNotHaveBean(EnrichmentEngine.class)
            .doesNotHaveBean(EnrichmentJobHandler.class));
    }

    @Test
    @DisplayName("should wire nothing without a source, even when enabled")
    void shouldWireNothingWhenThereIsNoSource() {

        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEnrichmentAutoConfig.class))
            .withBean(ReactiveAiStructuredPort.class, Stubs::model)
            .withBean(ReactiveJobQueuePort.class, Stubs.Queue::new)
            .withPropertyValues(ENABLED)
            .run(context -> assertThat(context).doesNotHaveBean(EnrichmentEngine.class));
    }

    @Test
    @DisplayName("should wire the engine and the job handler when enabled, with an open budget and no schedule")
    void shouldWireTheEngineWhenEnabled() {

        base.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(EnrichmentEngine.class)
                .hasSingleBean(EnrichmentJobHandler.class)
                .hasSingleBean(BatchBudget.class)
                .doesNotHaveBean(EnrichmentSweepSchedules.class)
                .doesNotHaveBean(EnrichmentAdminController.class));
    }

    @Test
    @DisplayName("should register the follower that names the batches a sweep schedule queued")
    void shouldRegisterTheRunFollowerWhenEnabled() {

        base.withPropertyValues(ENABLED).run(context -> assertThat(context).hasSingleBean(EnrichmentRunFollower.class));
    }

    @Test
    @DisplayName("should register the port that enqueues given rows now")
    void shouldRegisterTheEnqueuePortWhenEnabled() {

        base.withPropertyValues(ENABLED).run(context -> {

            assertThat(context).hasSingleBean(ReactiveEnrichmentQueuePort.class);
            assertThat(ReactorFlow
                .toMono(context.getBean(ReactiveEnrichmentQueuePort.class).enqueue(Stubs.NAME, List.of(Stubs.ROW)))
                .block()
                .reason()).isEqualTo(EnqueueResult.Reason.QUEUED);
        });
    }

    @Test
    @DisplayName("should register no trigger listener unless the application declares a trigger")
    void shouldRegisterNoTriggerListenerWhenNoTriggerIsDeclared() {

        base.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).doesNotHaveBean(EnrichmentTriggerListener.class));
    }

    @Test
    @DisplayName("should register the trigger listener when the application declares a trigger")
    void shouldRegisterTheTriggerListenerWhenTriggerIsDeclared() {

        base.withPropertyValues(ENABLED)
            .withBean(TRIGGER, EnrichmentTrigger.class,
                () -> EnrichmentTrigger.onCreate(Stubs.NAME, String.class, Function.identity()))
            .run(context -> assertThat(context).hasSingleBean(EnrichmentTriggerListener.class));
    }

    @Test
    @DisplayName("should refuse to start with a trigger naming a source nobody declared")
    void shouldFailTheStartupWhenTriggerNamesNoSource() {

        base.withPropertyValues(ENABLED)
            .withBean(TRIGGER, EnrichmentTrigger.class,
                () -> EnrichmentTrigger.onCreate("nobody", String.class, Function.identity()))
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("should register no trigger listener while the engine is off, even with a trigger")
    void shouldRegisterNoTriggerListenerWhenNotEnabled() {

        base.withBean(TRIGGER, EnrichmentTrigger.class,
            () -> EnrichmentTrigger.onCreate(Stubs.NAME, String.class, Function.identity()))
            .run(context -> assertThat(context).doesNotHaveBean(EnrichmentTriggerListener.class)
                .doesNotHaveBean(ReactiveEnrichmentQueuePort.class));
    }

    @Test
    @DisplayName("should read the budget from the quota governor when it exists")
    void shouldUseTheQuotaBudgetWhenGovernorExists() {

        final QuotaStatus status
            = QuotaStatus.of(List.of(new ModelQuota("m", 0, REMAINING, REMAINING, Instant.EPOCH, null)),
                new ModelQuota("e", 0, 1, 1, Instant.EPOCH, null), Instant.EPOCH);
        final AiQuotaGovernor governor = mock(AiQuotaGovernor.class);

        given(governor.status()).willReturn(Mono.just(status));
        base.withBean(AiQuotaGovernor.class, () -> governor)
            .withPropertyValues(ENABLED, "ultima-nexus.ai.enrichment.reserve-requests=" + RESERVE)
            .run(context -> assertThat(context.getBean(BatchBudget.class).allowance().block().batches())
                .isEqualTo(REMAINING - RESERVE));
    }

    @Test
    @DisplayName("should register one sweep schedule per source when a scheduler exists")
    void shouldRegisterTheSweepSchedulesWhenScheduleExists() {

        final ScheduledTaskPort scheduler = mock(ScheduledTaskPort.class);

        base.withBean(ScheduledTaskPort.class, () -> scheduler).withPropertyValues(ENABLED).run(context -> {

            assertThat(context).hasSingleBean(EnrichmentSweepSchedules.class);
            verify(scheduler).registerReactive(
                argThat(definition -> (EnrichmentSweepSchedules.PREFIX + Stubs.NAME).equals(definition.name())), any());
        });
    }

    @Test
    @DisplayName("should open the run-now route only when a role is configured")
    void shouldOpenTheRouteOnlyWhenRoleIsConfigured() {

        web.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).doesNotHaveBean(EnrichmentAdminController.class));
        web.withPropertyValues(ENABLED, ROLE)
            .run(context -> assertThat(context).hasSingleBean(EnrichmentAdminController.class));
    }

    @Test
    @DisplayName("should open the blocking routes on a servlet application only when a role is configured")
    void shouldOpenTheServletRoutesOnlyWhenRoleIsConfigured() {

        servlet.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).doesNotHaveBean(ServletEnrichmentAdminController.class)
                .doesNotHaveBean(EnrichmentAdminController.class));
        servlet.withPropertyValues(ENABLED, ROLE)
            .run(context -> assertThat(context).hasSingleBean(ServletEnrichmentAdminController.class)
                .doesNotHaveBean(EnrichmentAdminController.class));
        web.withPropertyValues(ENABLED, ROLE)
            .run(context -> assertThat(context).doesNotHaveBean(ServletEnrichmentAdminController.class));
    }

    @Test
    @DisplayName("should register the port that redoes given rows, apart from the enqueue port")
    void shouldRegisterTheReprocessPortWhenEnabled() {

        base.withPropertyValues(ENABLED).run(context -> {

            assertThat(context).hasSingleBean(ReactiveEnrichmentReprocessPort.class)
                .hasSingleBean(ReactiveEnrichmentQueuePort.class);
            assertThat(ReactorFlow.toMono(context.getBean(ReactiveEnrichmentReprocessPort.class)
                .reprocess(Stubs.NAME, ReprocessRequest.ofIds(List.of(Stubs.ENRICHED)))).block().reason())
                .isEqualTo(ReprocessResult.Reason.QUEUED);
        });
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEnrichmentAutoConfig.class))
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveEnrichmentReprocessPort.class));
    }

    @Test
    @DisplayName("should refuse to start with a blank role rather than open the route")
    void shouldFailTheStartupWhenTheRoleIsBlank() {

        web.withPropertyValues(ENABLED, "ultima-nexus.ai.enrichment.admin.role= ")
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("should refuse negative or zero settings")
    void shouldFailTheStartupWhenSettingIsOutOfRange() {

        base.withPropertyValues(ENABLED, "ultima-nexus.ai.enrichment.reserve-requests=-1")
            .run(context -> assertThat(context).hasFailed());
        base.withPropertyValues(ENABLED, "ultima-nexus.ai.enrichment.sweep.interval=0s")
            .run(context -> assertThat(context).hasFailed());
    }

    /**
     * A job queue built the way the R2DBC one is: it reads the definition of every handler while it is created.
     */
    @Configuration(proxyBeanMethods = false)
    static class QueueNeedingHandlers {

        @Bean
        ReactiveJobQueuePort queue(final ObjectProvider<ReactiveJobHandler> handlers) {

            handlers.orderedStream().forEach(ReactiveJobHandler::definition);
            return new Stubs.Queue();
        }
    }
}
