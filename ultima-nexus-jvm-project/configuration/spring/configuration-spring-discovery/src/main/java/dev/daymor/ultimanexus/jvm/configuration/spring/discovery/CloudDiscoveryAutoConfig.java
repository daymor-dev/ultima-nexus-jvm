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

package dev.daymor.ultimanexus.jvm.configuration.spring.discovery;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.InstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.infrastructure.discovery.cloud.DiscoveryClientServiceResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.discovery.cloud.ReactiveDiscoveryClientServiceResolver;

/**
 * Spring Boot auto-configuration that swaps in dynamic service discovery
 * when a Spring Cloud registry is present.
 *
 * <p>
 * Registers a resolver backed by the application's
 * {@link DiscoveryClient} — whichever registry supplies it: Consul, Eureka,
 * or Kubernetes-native discovery. It is ordered before
 * {@link DiscoveryAutoConfig} so its resolver wins the
 * {@code @ConditionalOnMissingBean} race against the static one; with no
 * registry on the classpath nothing here applies and the configured static
 * resolver remains.
 * </p>
 *
 * <p>
 * The blocking and reactive halves are separate nested configurations, each
 * guarded on its own client type. The guard must sit on the enclosing class
 * rather than on the bean method: a condition on the method cannot prevent
 * the method's own signature from being resolved, so a missing
 * {@code ReactiveDiscoveryClient} would fail the context while the condition
 * was still being evaluated.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DiscoveryAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(before = DiscoveryAutoConfig.class)
public class CloudDiscoveryAutoConfig {

    /**
     * Registers the blocking resolver over the application's registry
     * client.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @AutoConfiguration
    @ConditionalOnClass(DiscoveryClient.class)
    public static class BlockingDiscoveryConfiguration {

        /**
         * Registers the registry-backed blocking resolver.
         *
         * @param  discoveryClient the application's registry client.
         * @param  selector        the active instance selector.
         * @return                 the registry-backed service resolver.
         */
        @Bean
        @ConditionalOnBean(DiscoveryClient.class)
        @ConditionalOnMissingBean(ServiceResolverPort.class)
        public ServiceResolverPort ultimaNexusCloudServiceResolver(
            final DiscoveryClient discoveryClient, final InstanceSelector selector) {

            return new DiscoveryClientServiceResolver(discoveryClient, selector);
        }
    }

    /**
     * Registers the reactive resolver over the application's reactive
     * registry client.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @AutoConfiguration
    @ConditionalOnClass(ReactiveDiscoveryClient.class)
    public static class ReactiveDiscoveryConfiguration {

        /**
         * Registers the registry-backed reactive resolver, so a reactive
         * application never performs the registry lookup on an event-loop
         * thread.
         *
         * @param  discoveryClient the application's reactive registry
         *                         client.
         * @param  selector        the active instance selector.
         * @return                 the registry-backed reactive service
         *                         resolver.
         */
        @Bean
        @ConditionalOnBean(ReactiveDiscoveryClient.class)
        @ConditionalOnMissingBean(ReactiveServiceResolverPort.class)
        public ReactiveServiceResolverPort ultimaNexusCloudReactiveServiceResolver(
            final ReactiveDiscoveryClient discoveryClient, final InstanceSelector selector) {

            return new ReactiveDiscoveryClientServiceResolver(discoveryClient, selector);
        }
    }
}
