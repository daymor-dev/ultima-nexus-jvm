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

package dev.daymor.ultimanexus.jvm.configuration.spring.observation;

import java.util.List;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationPredicate;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.NoOpMetricsRecorder;
import dev.daymor.ultimanexus.jvm.infrastructure.observation.FrameworkObservationConvention;
import dev.daymor.ultimanexus.jvm.infrastructure.observation.FrameworkObservedAspect;
import dev.daymor.ultimanexus.jvm.infrastructure.observation.MicrometerMetricsRecorder;

/**
 * Spring Boot auto-configuration that wires the framework's
 * {@link FrameworkObservedAspect} and
 * {@link FrameworkObservationConvention}, giving every
 * {@code @Observed} entity full-coverage observation of its
 * generated service operations.
 *
 * <p>
 * Generated {@code @Service} classes carry a class-level
 * {@code @io.micrometer.observation.annotation.Observed}. The
 * {@link FrameworkObservedAspect} registered here matches on the
 * bean's concrete class ({@code @target}), so it observes every
 * public service method — including the CRUD operations inherited as
 * {@code default} interface methods, which Micrometer's own
 * {@code @within}-based aspect cannot see. Without an aspect bean the
 * annotation is inert.
 * </p>
 *
 * <p>
 * Activation is conditional on two things: AspectJ and the Micrometer
 * Observation API on the classpath ({@link FrameworkObservedAspect}),
 * and the runtime toggle
 * {@code ultima-nexus.observability.enabled} left at its default or
 * set to {@code true}. The aspect is wired against the
 * {@link ObservationRegistry} when one is present (Spring Boot
 * publishes one with any actuator / metrics / tracing starter); when
 * none exists, it binds the no-op registry so the generated
 * annotations stay inert at zero cost.
 * </p>
 *
 * <p>
 * To narrow which operations are recorded, set
 * {@code ultima-nexus.observability.operations} to a comma-separated
 * list of operation names (for example {@code save, deleteById});
 * this registers an {@link OperationObservationPredicate}. Leaving it
 * empty observes every operation. For finer control, register any
 * Micrometer {@link ObservationPredicate} bean directly.
 * </p>
 *
 * {@snippet :
 * // application.properties
 * // ultima-nexus.observability.enabled = true (default)
 * // ultima-nexus.observability.operations = save, deleteById (optional; empty = all)
 * }
 *
 * @author Malcolm Rozé
 * @see    FrameworkObservedAspect
 * @see    FrameworkObservationConvention
 * @see    OperationObservationPredicate
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(FrameworkObservedAspect.class)
@ConditionalOnProperty(prefix = "ultima-nexus.observability", name = "enabled", matchIfMissing = true)
public class ObservationAutoConfig {

    /** Property holding the comma-separated operation allow-list. */
    private static final String OPERATIONS_PROPERTY = "ultima-nexus.observability.operations";

    /**
     * Registers a real {@link ObservationRegistry} when none is
     * present in the context, so the framework observations the
     * generated services emit are routed through a live pipeline
     * (instead of the no-op registry) without requiring the
     * application to pull in actuator. Actuator-equipped applications
     * publish their own {@code ObservationRegistry} and this bean
     * backs off.
     *
     * @return the live observation registry.
     */
    @Bean
    @ConditionalOnMissingBean
    public ObservationRegistry ultimaNexusObservationRegistry() {

        return ObservationRegistry.create();
    }

    /**
     * Registers the framework observation convention applying
     * standard span naming and low-cardinality tagging to every
     * observation opened by the aspect.
     *
     * @return the framework convention.
     */
    @Bean
    @ConditionalOnMissingBean
    public FrameworkObservationConvention ultimaNexusObservationConvention() {

        return new FrameworkObservationConvention();
    }

    /**
     * Registers the framework {@link FrameworkObservedAspect}, wired
     * with the convention and the application's
     * {@link ObservationRegistry}.
     *
     * @param  registry   the application's observation registry.
     * @param  convention the framework convention bean.
     * @return            the configured aspect.
     */
    @Bean
    @ConditionalOnMissingBean
    public FrameworkObservedAspect ultimaNexusObservedAspect(
        final ObservationRegistry registry, final FrameworkObservationConvention convention) {

        return new FrameworkObservedAspect(registry, convention);
    }

    /**
     * Registers the {@link OperationObservationPredicate} that
     * narrows recording to the operations named in
     * {@code ultima-nexus.observability.operations}. Active only when
     * that property is present and non-empty.
     *
     * @param  environment the Spring environment supplying the
     *                     operation allow-list.
     * @return             the configured predicate.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.observability", name = "operations")
    @ConditionalOnMissingBean(OperationObservationPredicate.class)
    public OperationObservationPredicate ultimaNexusOperationObservationPredicate(final Environment environment) {

        final List<String> operations
            = Binder.get(environment).bind(OPERATIONS_PROPERTY, Bindable.listOf(String.class)).orElse(List.of());
        return new OperationObservationPredicate(operations);
    }

    /**
     * Registers the Micrometer-backed {@link MetricsRecorder} when a
     * {@link MeterRegistry} is present (any actuator / metrics
     * starter publishes one), so the per-operation business metrics
     * the generated stack records land in the application's metrics
     * backend.
     *
     * @param  registry the application's meter registry.
     * @return          the Micrometer metrics recorder.
     */
    @Bean
    @ConditionalOnBean(MeterRegistry.class)
    @ConditionalOnMissingBean(MetricsRecorder.class)
    public MetricsRecorder ultimaNexusMetricsRecorder(final MeterRegistry registry) {

        return new MicrometerMetricsRecorder(registry);
    }

    /**
     * Registers a no-op {@link MetricsRecorder} when no
     * {@link MeterRegistry} (hence no Micrometer-backed recorder) is
     * present, so generated code can always inject and call the port
     * unconditionally at zero cost.
     *
     * @return the no-op metrics recorder.
     */
    @Bean
    @ConditionalOnMissingBean(MetricsRecorder.class)
    public MetricsRecorder ultimaNexusNoOpMetricsRecorder() {

        return new NoOpMetricsRecorder();
    }
}
