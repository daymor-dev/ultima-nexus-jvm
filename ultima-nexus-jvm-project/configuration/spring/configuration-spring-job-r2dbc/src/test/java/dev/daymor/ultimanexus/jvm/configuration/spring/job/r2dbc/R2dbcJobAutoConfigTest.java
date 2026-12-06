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

package dev.daymor.ultimanexus.jvm.configuration.spring.job.r2dbc;

import java.util.concurrent.Flow;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.configuration.spring.job.JobSupportAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.ReactiveJobSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.ReactiveJobWorker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.mock;

/**
 * Boot-context test proving the reactive job queue is wired only for an
 * application that declares a reactive handler, and its worker only where it
 * is enabled.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcJobAutoConfigTest {

    /** Keeps the worker from polling during a test. */
    private static final String START_DELAY = "ultima-nexus.job.start-delay=1h";

    /** Boot-context runner over a stand-in connection factory whose table is never provisioned. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(ConnectionFactory.class, () -> mock(ConnectionFactory.class))
            .withBean(ReactiveJobSchemaInitializer.class, () -> mock(ReactiveJobSchemaInitializer.class))
            .withPropertyValues(START_DELAY)
            .withConfiguration(AutoConfigurations.of(JobSupportAutoConfig.class, R2dbcJobAutoConfig.class));

    @Test
    void shouldWireTheQueueAndWorkerWhenTheApplicationDeclaresHandler() {

        runner.withBean(TranscodeHandler.class, TranscodeHandler::new)
            .run(context -> assertThat(context).hasSingleBean(ReactiveJobQueuePort.class)
                .hasSingleBean(ReactiveJobWorker.class));
    }

    @Test
    void shouldLeaveTheQueueOutWhenNoHandlerIsDeclared() {

        runner.run(context -> assertThat(context).doesNotHaveBean(ReactiveJobQueuePort.class));
    }

    @Test
    void shouldLeaveTheWorkerOutWhenTheInstanceOnlyEnqueues() {

        runner.withBean(TranscodeHandler.class, TranscodeHandler::new)
            .withPropertyValues("ultima-nexus.job.worker.enabled=false")
            .run(context -> assertThat(context).hasSingleBean(ReactiveJobQueuePort.class)
                .doesNotHaveBean(ReactiveJobWorker.class));
    }

    @Test
    void shouldBoundTheSchemaWaitByTheStartupTimeoutAndNameTheDatabase() {

        new ApplicationContextRunner().withBean(ConnectionFactory.class, SilentConnectionFactory::new)
            .withBean(TranscodeHandler.class, TranscodeHandler::new)
            .withPropertyValues(START_DELAY, "ultima-nexus.startup.timeout=1s",
                "spring.r2dbc.url=r2dbc:postgresql://user:secret@db.internal:5432/jobs?sslmode=require")
            .withConfiguration(AutoConfigurations.of(JobSupportAutoConfig.class, R2dbcJobAutoConfig.class))
            .run(context -> assertThat(context.getStartupFailure()).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("the background-job schema")
                .hasMessageContaining("r2dbc:postgresql://db.internal:5432/jobs")
                .hasMessageContaining("ultima-nexus.startup.timeout")
                .hasMessageNotContaining("secret"));
    }

    @Test
    void shouldProvisionTheJobTableByDefault() {

        lazy().run(context -> assertThat(context).hasSingleBean(ReactiveJobSchemaInitializer.class));
    }

    @Test
    void shouldLeaveTheJobTableToTheMigrationsWhenSchemaInitializationIsOff() {

        lazy().withPropertyValues("ultima-nexus.job.initialize-schema=false")
            .run(context -> assertThat(context).hasNotFailed()
                .doesNotHaveBean(ReactiveJobSchemaInitializer.class)
                .hasSingleBean(ReactiveJobQueuePort.class));
    }

    private static ApplicationContextRunner lazy() {

        // Nothing is instantiated, so the initializer that would run its DDL against a stand-in database is only
        // defined.
        return new ApplicationContextRunner().withBean(ConnectionFactory.class, () -> mock(ConnectionFactory.class))
            .withBean(TranscodeHandler.class, TranscodeHandler::new)
            .withPropertyValues(START_DELAY)
            .withInitializer(context -> context.addBeanFactoryPostProcessor(beans -> {

                for (final String name: beans.getBeanDefinitionNames()) {

                    beans.getBeanDefinition(name).setLazyInit(true);
                }
            }))
            .withConfiguration(AutoConfigurations.of(JobSupportAutoConfig.class, R2dbcJobAutoConfig.class));
    }

    /**
     * A connection factory that never hands out a connection, as an unreachable database does.
     */
    static final class SilentConnectionFactory implements ConnectionFactory {

        @Override
        public Publisher<? extends Connection> create() {

            return Mono.never();
        }

        @Override
        public ConnectionFactoryMetadata getMetadata() {

            return () -> "silent";
        }
    }

    /**
     * A reactive handler the application under test declares.
     */
    static final class TranscodeHandler implements ReactiveJobHandler {

        @Override
        public JobDefinition definition() {

            return JobDefinition.of("track.transcode");
        }

        @Override
        public Flow.Publisher<Void> handle(final Job job) {

            return subscriber -> {

                // Never claimed: the stand-in connection factory holds no jobs.
            };
        }
    }
}
