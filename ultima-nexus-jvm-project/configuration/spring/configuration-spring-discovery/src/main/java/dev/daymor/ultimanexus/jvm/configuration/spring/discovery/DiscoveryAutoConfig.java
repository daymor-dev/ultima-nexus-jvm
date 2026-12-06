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
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.BlockingServiceResolverAdapter;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.InstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.RoundRobinInstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.StaticServiceResolver;
import dev.daymor.ultimanexus.jvm.configuration.spring.http.HttpClientProperties;

/**
 * Spring Boot auto-configuration that wires the framework's service
 * discovery.
 *
 * <p>
 * Registers the resolver a generated {@code @CallHttp} adapter consults to
 * turn its logical service name into a live instance. The default is the
 * configured static resolver over {@code ultima-nexus.http.services.*}, so
 * an application without a registry behaves exactly as it did before
 * discovery existed. When a Spring Cloud registry is on the classpath the
 * dynamic backend registers instead — see
 * {@link CloudDiscoveryAutoConfig} — and either is replaced outright by an
 * application-supplied {@link ServiceResolverPort}.
 * </p>
 *
 * <p>
 * The instance selector is a separate bean from the resolver so an
 * application can change how traffic is spread across instances (sticky,
 * zone-preferring, weighted) without touching which instances exist.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ServiceResolverPort
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(HttpClientProperties.class)
public class DiscoveryAutoConfig {

    /**
     * Registers the default round-robin instance selector.
     *
     * @return the default instance selector.
     */
    @Bean
    @ConditionalOnMissingBean
    public InstanceSelector ultimaNexusInstanceSelector() {

        return new RoundRobinInstanceSelector();
    }

    /**
     * Registers the configured static resolver, used when no dynamic
     * discovery backend is present.
     *
     * @param  properties the bound {@code ultima-nexus.http.*} properties.
     * @param  selector   the active instance selector.
     * @return            the default service resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public ServiceResolverPort ultimaNexusServiceResolver(
        final HttpClientProperties properties, final InstanceSelector selector) {

        return new StaticServiceResolver(properties.baseUrls(), selector);
    }

    /**
     * Registers the reactive view over the active resolver.
     *
     * <p>
     * Adapting the blocking resolver is correct only because the default
     * resolver answers from memory. A registry-backed reactive resolver is
     * registered by {@link CloudDiscoveryAutoConfig} ahead of this one, so
     * a network lookup is never adapted onto an event-loop thread.
     * </p>
     *
     * @param  resolver the active blocking resolver.
     * @return          the reactive service resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveServiceResolverPort ultimaNexusReactiveServiceResolver(final ServiceResolverPort resolver) {

        return new BlockingServiceResolverAdapter(resolver);
    }
}
