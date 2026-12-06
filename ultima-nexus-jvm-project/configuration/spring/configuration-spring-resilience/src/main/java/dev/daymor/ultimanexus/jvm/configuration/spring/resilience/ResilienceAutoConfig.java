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

package dev.daymor.ultimanexus.jvm.configuration.spring.resilience;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.NoOpMetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceGate;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceOperationBinding;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.SemaphoreResilienceGate;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience.MeteredResilienceGate;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience.ReactiveResilienceGuard;

/**
 * Spring Boot auto-configuration wiring the inbound-resilience runtime.
 *
 * <p>
 * Registers the gate that enforces each policy — the JDK-only semaphore
 * bulkhead wrapped in the metering decorator, so saturation is observable
 * without the application configuring anything — the resolver that merges an
 * entity's selected policy name with the operator's
 * {@code ultima-nexus.resilience.*} values, the registrar that wraps each
 * guarded service bean, and the reactive guard for the WebFlux path.
 * </p>
 *
 * <p>
 * Every bean is {@link ConditionalOnMissingBean}, so an application that
 * supplies its own {@link ResilienceGate} — over a different bulkhead
 * primitive, or a managed pool — replaces the default while keeping the
 * registrar, the metrics, and the generated bindings working unchanged. Setting
 * {@code ultima-nexus.resilience.enabled = false} disables the whole runtime:
 * the registrar is not registered and no service is proxied.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ResilienceGate
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(ResilienceProperties.class)
@ConditionalOnProperty(
    prefix = "ultima-nexus.resilience",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class ResilienceAutoConfig {

    /**
     * Registers the gate enforcing each resolved policy, metered so shed and
     * timed-out calls are visible.
     *
     * @param  metrics the optional neutral metrics seam.
     * @return         the resilience gate.
     */
    @Bean
    @ConditionalOnMissingBean(ResilienceGate.class)
    public ResilienceGate ultimaNexusResilienceGate(final ObjectProvider<MetricsRecorder> metrics) {

        return new MeteredResilienceGate(new SemaphoreResilienceGate(),
            metrics.getIfAvailable(NoOpMetricsRecorder::new));
    }

    /**
     * Registers the resolver merging a selected policy name with the
     * operator's configured values.
     *
     * @param  properties the operator-tuned resilience values.
     * @return            the policy resolver.
     */
    @Bean
    @ConditionalOnMissingBean(ResiliencePolicyResolver.class)
    public ResiliencePolicyResolver ultimaNexusResiliencePolicyResolver(final ResilienceProperties properties) {

        return new ResiliencePolicyResolver(properties);
    }

    /**
     * Registers the post-processor that wraps each guarded service bean.
     *
     * @param  bindings      the generated binding beans.
     * @param  resolver      the policy resolver.
     * @param  gate          the gate enforcing the policy on a blocking call.
     * @param  reactiveGuard the guard enforcing the policy on a reactive
     *                       pipeline.
     * @return               the resilience registrar.
     */
    @Bean
    @ConditionalOnMissingBean(ResilienceRegistrar.class)
    public ResilienceRegistrar ultimaNexusResilienceRegistrar(
        final ObjectProvider<ResilienceOperationBinding> bindings, final ResiliencePolicyResolver resolver,
        final ResilienceGate gate, final ReactiveResilienceGuard reactiveGuard) {

        return new ResilienceRegistrar(bindings, resolver, gate, reactiveGuard);
    }

    /**
     * Registers the guard applying a policy to a reactive pipeline.
     *
     * @return the reactive resilience guard.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveResilienceGuard.class)
    public ReactiveResilienceGuard ultimaNexusReactiveResilienceGuard() {

        return new ReactiveResilienceGuard();
    }
}
