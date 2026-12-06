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

package dev.daymor.ultimanexus.jvm.configuration.spring.job.jdbc;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobQueuePort;
import dev.daymor.ultimanexus.jvm.configuration.spring.job.JobSupportAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorker;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc.JobSchemaInitializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.mock;

/**
 * Boot-context test proving the relational job queue is wired only for an
 * application that declares a handler, and its worker only where it is
 * enabled.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcJobAutoConfigTest {

    /** Keeps the worker from polling during a test. */
    private static final String START_DELAY = "ultima-nexus.job.start-delay=1h";

    /** Boot-context runner over a stand-in data source whose table is never provisioned. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(DataSource.class, () -> mock(DataSource.class))
            .withBean(JobSchemaInitializer.class, () -> mock(JobSchemaInitializer.class))
            .withPropertyValues(START_DELAY)
            .withConfiguration(AutoConfigurations.of(JobSupportAutoConfig.class, JdbcJobAutoConfig.class));

    @Test
    void shouldWireTheQueueAndWorkerWhenTheApplicationDeclaresHandler() {

        runner.withBean(ReportHandler.class, ReportHandler::new)
            .run(context -> assertThat(context).hasSingleBean(JobQueuePort.class).hasSingleBean(JobWorker.class));
    }

    @Test
    void shouldLeaveTheQueueOutWhenNoHandlerIsDeclared() {

        runner.run(context -> assertThat(context).doesNotHaveBean(JobQueuePort.class));
    }

    @Test
    void shouldLeaveTheWorkerOutWhenTheInstanceOnlyEnqueues() {

        runner.withBean(ReportHandler.class, ReportHandler::new)
            .withPropertyValues("ultima-nexus.job.worker.enabled=false")
            .run(context -> assertThat(context).hasSingleBean(JobQueuePort.class).doesNotHaveBean(JobWorker.class));
    }

    @Test
    void shouldProvisionTheJobTableByDefault() {

        lazy().withBean(ReportHandler.class, ReportHandler::new)
            .run(context -> assertThat(context).hasSingleBean(JobSchemaInitializer.class));
    }

    @Test
    void shouldLeaveTheJobTableToTheMigrationsWhenSchemaInitializationIsOff() {

        lazy().withBean(ReportHandler.class, ReportHandler::new)
            .withPropertyValues("ultima-nexus.job.initialize-schema=false")
            .run(context -> assertThat(context).hasNotFailed()
                .doesNotHaveBean(JobSchemaInitializer.class)
                .hasSingleBean(JobQueuePort.class));
    }

    private static ApplicationContextRunner lazy() {

        // Nothing is instantiated, so the initializer that would run its DDL against a stand-in database is only
        // defined.
        return new ApplicationContextRunner().withBean(DataSource.class, () -> mock(DataSource.class))
            .withPropertyValues(START_DELAY)
            .withInitializer(context -> context.addBeanFactoryPostProcessor(beans -> {

                for (final String name: beans.getBeanDefinitionNames()) {

                    beans.getBeanDefinition(name).setLazyInit(true);
                }
            }))
            .withConfiguration(AutoConfigurations.of(JobSupportAutoConfig.class, JdbcJobAutoConfig.class));
    }

    /**
     * A handler the application under test declares.
     */
    static final class ReportHandler implements JobHandler {

        @Override
        public JobDefinition definition() {

            return JobDefinition.of("report.render");
        }

        @Override
        public void handle(final Job job) {

            // Never claimed: the stand-in data source holds no jobs.
        }
    }
}
