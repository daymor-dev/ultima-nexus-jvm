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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.time.Instant;
import java.util.List;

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

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.ReactiveEmbeddingReprocessPort;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunFollower;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;
import dev.daymor.ultimanexus.jvm.configuration.spring.job.JobSupportAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.job.r2dbc.R2dbcJobAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingBudget;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingJobHandler;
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
@DisplayName("AiEmbeddingIndexerAutoConfig")
class AiEmbeddingIndexerAutoConfigTest {

    /** The switch. */
    private static final String ENABLED = "ultima-nexus.ai.embedding-indexer.enabled=true";

    /** The embedding requests left. */
    private static final int REMAINING = 50;

    /** The requests the sweep keeps for searches. */
    private static final int RESERVE = 20;

    /** The role of the routes. */
    private static final String ROLE = "ultima-nexus.ai.embedding-indexer.admin.role=OPERATOR";

    /** A context with the beans the wiring needs. */
    private final ApplicationContextRunner base
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEmbeddingIndexerAutoConfig.class))
            .withBean(Stubs.Source.class, Stubs.Source::new)
            .withBean(Stubs.Vectors.class, Stubs.Vectors::new)
            .withBean(ReactiveJobQueuePort.class, Stubs.Queue::new);

    /** The same on the reactive web stack. */
    private final ReactiveWebApplicationContextRunner web = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(AiEmbeddingIndexerAutoConfig.class, AdminAutoConfig.class))
        .withBean(Stubs.Source.class, Stubs.Source::new)
        .withBean(Stubs.Vectors.class, Stubs.Vectors::new)
        .withBean(ReactiveJobQueuePort.class, Stubs.Queue::new);

    /** The same on the servlet web stack. */
    private final WebApplicationContextRunner servlet = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(AiEmbeddingIndexerAutoConfig.class, AdminAutoConfig.class))
        .withBean(Stubs.Source.class, Stubs.Source::new)
        .withBean(Stubs.Vectors.class, Stubs.Vectors::new)
        .withBean(ReactiveJobQueuePort.class, Stubs.Queue::new);

    @Test
    @DisplayName("should start when the job queue needs the handlers, as the R2DBC queue does, instead of a cycle")
    void shouldStartWhenTheJobQueueResolvesTheHandlersEagerly() {

        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEmbeddingIndexerAutoConfig.class))
            .withUserConfiguration(QueueNeedingHandlers.class)
            .withBean(Stubs.Source.class, Stubs.Source::new)
            .withBean(Stubs.Vectors.class, Stubs.Vectors::new)
            .withPropertyValues(ENABLED)
            .run(context -> {

                assertThat(context).hasNotFailed().hasSingleBean(EmbeddingJobHandler.class);
                assertThat(context.getBean(EmbeddingIndexer.class).sweep(Stubs.NAME).block().items()).isEqualTo(2);
            });
    }

    @Test
    @DisplayName("should start the R2DBC job queue with its own handler when the application declares no handler")
    void shouldStartTheR2dbcJobQueueWhenTheIndexerHandlerIsTheOnlyHandler() {

        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JobSupportAutoConfig.class, R2dbcJobAutoConfig.class,
                AiEmbeddingIndexerAutoConfig.class))
            .withBean(ConnectionFactory.class, () -> mock(ConnectionFactory.class))
            .withBean(Stubs.Source.class, Stubs.Source::new)
            .withBean(Stubs.Vectors.class, Stubs.Vectors::new)
            .withPropertyValues(ENABLED, "ultima-nexus.job.initialize-schema=false",
                "ultima-nexus.job.worker.enabled=false")
            .run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(ReactiveJobQueuePort.class)
                .hasSingleBean(EmbeddingIndexer.class)
                .hasSingleBean(EmbeddingJobHandler.class));
    }

    @Test
    @DisplayName("should be ordered after the vector store, the quota and the scheduler, and before the job queue")
    void shouldBeOrderedBeforeTheJobQueueItsHandlerStarts() {

        final AutoConfiguration order = AiEmbeddingIndexerAutoConfig.class.getAnnotation(AutoConfiguration.class);

        assertThat(order.afterName())
            .contains("dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector.PgVectorAutoConfig",
                "dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota.AiQuotaAutoConfig",
                "dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleAutoConfig")
            .doesNotContain(R2dbcJobAutoConfig.class.getName());
        assertThat(order.beforeName()).contains(R2dbcJobAutoConfig.class.getName());
    }

    @Test
    @DisplayName("should wire nothing unless enabled, and nothing without a source")
    void shouldWireNothingWhenNotEnabledOrWithoutSource() {

        base.run(context -> assertThat(context).doesNotHaveBean(EmbeddingIndexer.class)
            .doesNotHaveBean(EmbeddingJobHandler.class));
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEmbeddingIndexerAutoConfig.class))
            .withBean(Stubs.Vectors.class, Stubs.Vectors::new)
            .withBean(ReactiveJobQueuePort.class, Stubs.Queue::new)
            .withPropertyValues(ENABLED)
            .run(context -> assertThat(context).doesNotHaveBean(EmbeddingIndexer.class));
    }

    @Test
    @DisplayName("should wire the indexer and the job handler when enabled, with an open budget and no route")
    void shouldWireTheIndexerWhenEnabled() {

        base.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(EmbeddingIndexer.class)
                .hasSingleBean(EmbeddingJobHandler.class)
                .hasSingleBean(EmbeddingBudget.class)
                .doesNotHaveBean(EmbeddingSweepSchedules.class)
                .doesNotHaveBean(EmbeddingAdminController.class));
    }

    @Test
    @DisplayName("should read the budget from the governor's embedding model, minus the reserve")
    void shouldUseTheQuotaBudgetWhenGovernorExists() {

        final QuotaStatus status = QuotaStatus.of(List.of(new ModelQuota("m", 0, 1, 1, Instant.EPOCH, null)),
            new ModelQuota("e", 0, REMAINING, REMAINING, Instant.EPOCH, null), Instant.EPOCH);
        final AiQuotaGovernor governor = mock(AiQuotaGovernor.class);

        given(governor.status()).willReturn(Mono.just(status));
        base.withBean(AiQuotaGovernor.class, () -> governor)
            .withPropertyValues(ENABLED, "ultima-nexus.ai.embedding-indexer.reserve-requests=" + RESERVE)
            .run(context -> assertThat(context.getBean(EmbeddingBudget.class).allowance().block().batches())
                .isEqualTo(REMAINING - RESERVE));
    }

    @Test
    @DisplayName("should register one sweep schedule per collection when a scheduler exists")
    void shouldRegisterTheSweepSchedulesWhenScheduleExists() {

        final ScheduledTaskPort scheduler = mock(ScheduledTaskPort.class);

        base.withBean(ScheduledTaskPort.class, () -> scheduler).withPropertyValues(ENABLED).run(context -> {

            assertThat(context).hasSingleBean(EmbeddingSweepSchedules.class);
            verify(scheduler).registerReactive(
                argThat(definition -> (EmbeddingSweepSchedules.PREFIX + Stubs.NAME).equals(definition.name())), any());
        });
    }

    @Test
    @DisplayName("should open the operator routes only when a role is configured, and refuse a blank role")
    void shouldOpenTheRoutesOnlyWhenRoleIsConfigured() {

        web.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).doesNotHaveBean(EmbeddingAdminController.class));
        web.withPropertyValues(ENABLED, ROLE)
            .run(context -> assertThat(context).hasSingleBean(EmbeddingAdminController.class));
        web.withPropertyValues(ENABLED, "ultima-nexus.ai.embedding-indexer.admin.role= ")
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("should open the blocking routes on a servlet application only when a role is configured")
    void shouldOpenTheServletRoutesOnlyWhenRoleIsConfigured() {

        servlet.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).doesNotHaveBean(ServletEmbeddingAdminController.class)
                .doesNotHaveBean(EmbeddingAdminController.class));
        servlet.withPropertyValues(ENABLED, ROLE)
            .run(context -> assertThat(context).hasSingleBean(ServletEmbeddingAdminController.class)
                .doesNotHaveBean(EmbeddingAdminController.class));
        web.withPropertyValues(ENABLED, ROLE)
            .run(context -> assertThat(context).doesNotHaveBean(ServletEmbeddingAdminController.class));
    }

    @Test
    @DisplayName("should wire the run routes into the controllers and offer the follower of the sweep schedules")
    void shouldWireTheRunRoutesAndTheFollower() {

        web.withPropertyValues(ENABLED, ROLE)
            .run(context -> assertThat(context).hasSingleBean(RunRoutes.class)
                .hasSingleBean(EmbeddingSweepFollower.class)
                .getBean(RunFollower.class)
                .isInstanceOf(EmbeddingSweepFollower.class));
        servlet.withPropertyValues(ENABLED, ROLE)
            .run(context -> assertThat(context).hasSingleBean(RunRoutes.class)
                .hasSingleBean(ServletEmbeddingAdminController.class));
    }

    @Test
    @DisplayName("should register the port that embeds given rows again")
    void shouldRegisterTheReprocessPortWhenEnabled() {

        base.withPropertyValues(ENABLED).run(context -> {

            assertThat(context).hasSingleBean(ReactiveEmbeddingReprocessPort.class);
            assertThat(ReactorFlow.toMono(context.getBean(ReactiveEmbeddingReprocessPort.class)
                .reprocess(Stubs.NAME, EmbeddingReprocessRequest.ofIds(List.of("a")))).block().reason())
                .isEqualTo(EmbeddingReprocessResult.Reason.QUEUED);
        });
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiEmbeddingIndexerAutoConfig.class))
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveEmbeddingReprocessPort.class));
    }

    @Test
    @DisplayName("should refuse negative or zero settings")
    void shouldFailTheStartupWhenSettingIsOutOfRange() {

        base.withPropertyValues(ENABLED, "ultima-nexus.ai.embedding-indexer.reserve-requests=-1")
            .run(context -> assertThat(context).hasFailed());
        base.withPropertyValues(ENABLED, "ultima-nexus.ai.embedding-indexer.sweep.interval=0s")
            .run(context -> assertThat(context).hasFailed());
        base.withPropertyValues(ENABLED, "ultima-nexus.ai.embedding-indexer.deadline=0s")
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
