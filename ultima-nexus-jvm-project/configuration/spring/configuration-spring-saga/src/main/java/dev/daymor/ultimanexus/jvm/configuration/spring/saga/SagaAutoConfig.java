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

package dev.daymor.ultimanexus.jvm.configuration.spring.saga;

import java.time.Clock;
import java.util.UUID;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.saga.DefaultSagaCoordinator;
import dev.daymor.ultimanexus.jvm.application.contract.saga.InMemorySagaLog;
import dev.daymor.ultimanexus.jvm.application.contract.saga.MetricsSagaListener;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaCoordinatorPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaListener;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort;

/**
 * Spring Boot auto-configuration wiring saga orchestration.
 *
 * <p>
 * Registers the coordinator that runs a saga's steps and, on failure,
 * their compensations. The log it records progress into comes from
 * {@link JdbcSagaLogAutoConfig} when the application has a data source,
 * and otherwise defaults to the in-memory one here.
 * </p>
 *
 * <p>
 * The in-memory fallback is honest rather than ideal: it loses its
 * records with the process, so an interrupted saga is lost rather than
 * resumed. That is the right default for a test or a single-instance
 * application with no database, and adding a data source is what turns
 * recovery on.
 * </p>
 *
 * <p>
 * Every bean is {@link ConditionalOnMissingBean}, so an application that
 * runs its sagas on a workflow engine replaces the coordinator by
 * declaring its own without touching a step.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DefaultSagaCoordinator
 * @since  0.9.0
 */
@AutoConfiguration(after = JdbcSagaLogAutoConfig.class)
public class SagaAutoConfig {

    /**
     * Registers the in-memory log used when no persistent one is
     * present.
     *
     * @return the in-memory saga log.
     */
    @Bean
    @ConditionalOnMissingBean(SagaLogPort.class)
    public SagaLogPort ultimaNexusInMemorySagaLog() {

        return new InMemorySagaLog();
    }

    /**
     * Registers the listener counting what a saga does, when the
     * application records metrics.
     *
     * <p>
     * Sagas are worth watching precisely because their failures are
     * ordinary and their compensation failures are not, so the counters
     * come for free wherever a metrics recorder is already present.
     * </p>
     *
     * @param  recorder where measurements are routed.
     * @return          the saga listener.
     */
    @Bean
    @ConditionalOnBean(MetricsRecorder.class)
    @ConditionalOnMissingBean(SagaListener.class)
    public SagaListener ultimaNexusMetricsSagaListener(final MetricsRecorder recorder) {

        return new MetricsSagaListener(recorder);
    }

    /**
     * Registers the listener observing saga progress when nothing else
     * does.
     *
     * <p>
     * A no-op. Declaring a {@link SagaListener} bean is how an
     * application adds tracing without the coordinator knowing about it.
     * </p>
     *
     * @return the saga listener.
     */
    @Bean
    @ConditionalOnMissingBean(SagaListener.class)
    public SagaListener ultimaNexusSagaListener() {

        return new SagaListener() {

            // Observes nothing until an application supplies its own listener
        };
    }

    /**
     * Registers the coordinator running sagas against the active log.
     *
     * @param  log      where execution progress is recorded.
     * @param  listener what observes the run.
     * @return          the saga coordinator.
     */
    @Bean
    @ConditionalOnMissingBean(SagaCoordinatorPort.class)
    public SagaCoordinatorPort ultimaNexusSagaCoordinator(final SagaLogPort log, final SagaListener listener) {

        return new DefaultSagaCoordinator(log, listener, () -> UUID.randomUUID().toString(), Clock.systemUTC());
    }
}
