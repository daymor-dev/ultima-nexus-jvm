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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePortBinding;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.RetryPolicyFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.ReplicaRoutingPersistenceBehavior;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.RoutingDataSource;

/**
 * Spring Boot auto-configuration wiring the framework's persistence-behavior
 * runtime.
 *
 * <p>
 * Registers the {@link PersistencePolicyResolver} that merges each entity's
 * {@code @PersistencePolicy} selection with the {@code ultima-nexus.persistence.*}
 * values, and the {@link PersistenceBehaviorRegistrar} bean post-processor that
 * wraps each generated output-port bean with the retry, read-replica-routing, and
 * port-metrics behaviors the resolved policy carries. The runtime is contributed
 * only when the neutral persistence-behavior contract and Spring's retry engine
 * are on the classpath and {@code ultima-nexus.persistence.enabled} is not
 * {@code false}; each bean backs off when the application supplies its own.
 * </p>
 *
 * <p>
 * Read-replica routing is contributed by the companion
 * {@code spring-persistence-routing} module and picked up here through an
 * {@link ObjectProvider}, so an application without that module (or with
 * {@code read-replica.enabled=false}) simply carries no routing behavior and every
 * read uses the primary datasource.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PersistenceProperties
 * @see    PersistenceBehaviorRegistrar
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass({
    PersistenceBehavior.class, RetryPolicyFactory.class
})
@ConditionalOnProperty(
    prefix = "ultima-nexus.persistence",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(PersistenceProperties.class)
@SuppressWarnings({
    "checkstyle:HideUtilityClassConstructor", "PMD.UseUtilityClass"
})
public class PersistenceAutoConfig {

    /**
     * Registers the bean post-processor that wraps generated output-port beans
     * with their resolved persistence behaviors.
     *
     * <p>
     * Returned {@code static} so the post-processor is instantiated early enough
     * to see every generated output-port bean; the port bindings and the metrics
     * / routing backends are resolved lazily through {@link ObjectProvider} so
     * declaring them here does not force eager instantiation. The stateless
     * {@link PersistencePolicyResolver} is built directly from the bound
     * properties — it needs no separate bean and no ordering guarantee.
     * </p>
     *
     * @param  bindingsProvider       provider of the generated port-binding beans.
     * @param  metricsProvider        provider of the metrics recorder.
     * @param  replicaRoutingProvider provider of the replica-routing behavior.
     * @param  behaviorsProvider      provider of every application-supplied
     *                                {@link PersistenceBehavior} bean.
     * @param  properties             the operator-tuned persistence values.
     * @return                        the persistence-behavior registrar.
     */
    @Bean
    @ConditionalOnMissingBean
    public static PersistenceBehaviorRegistrar ultimaNexusPersistenceBehaviorRegistrar(
        final ObjectProvider<PersistencePortBinding> bindingsProvider,
        final ObjectProvider<MetricsRecorder> metricsProvider,
        final ObjectProvider<ReplicaRoutingPersistenceBehavior> replicaRoutingProvider,
        final ObjectProvider<PersistenceBehavior> behaviorsProvider, final PersistenceProperties properties) {

        return new PersistenceBehaviorRegistrar(bindingsProvider, new PersistencePolicyResolver(properties),
            metricsProvider, replicaRoutingProvider, behaviorsProvider, properties.readReplica().enabled());
    }

    /**
     * Nested configuration registering the read-replica routing behavior when the
     * routing module is on the classpath and
     * {@code ultima-nexus.persistence.read-replica.enabled} is {@code true}.
     *
     * <p>
     * The behavior sends the reads of every replica-opted entity to the replica;
     * the routing datasource assembly (primary + replica behind a
     * {@code LazyConnectionDataSourceProxy}) is supplied by the application, whose
     * datasource topology the framework cannot presume. Nested so the outer
     * auto-config carries no hard dependency on the optional routing module.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(RoutingDataSource.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.persistence.read-replica", name = "enabled", havingValue = "true")
    public static class ReplicaRoutingConfiguration {

        /**
         * Registers the read-replica routing behavior the registrar folds into a
         * replica-opted port's chain.
         *
         * @return the replica-routing persistence behavior.
         */
        @Bean
        @ConditionalOnMissingBean
        public ReplicaRoutingPersistenceBehavior ultimaNexusReplicaRoutingBehavior() {

            return new ReplicaRoutingPersistenceBehavior();
        }
    }
}
