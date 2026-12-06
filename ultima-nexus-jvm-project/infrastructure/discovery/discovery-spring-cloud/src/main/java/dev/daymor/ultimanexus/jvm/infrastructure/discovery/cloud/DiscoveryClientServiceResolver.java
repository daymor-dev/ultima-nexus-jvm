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

package dev.daymor.ultimanexus.jvm.infrastructure.discovery.cloud;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.cloud.client.discovery.DiscoveryClient;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.InstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceUnavailableException;

// Vendor type-name collision: the framework's ServiceInstance is imported; Spring
// Cloud's org.springframework.cloud.client.ServiceInstance is referenced by FQN.

/**
 * {@link ServiceResolverPort} backed by a Spring Cloud
 * {@link DiscoveryClient}.
 *
 * <p>
 * The dynamic discovery backend. Because {@link DiscoveryClient} is Spring
 * Cloud's own abstraction over every registry it supports, this single
 * implementation covers Consul, Eureka, and Kubernetes-native discovery —
 * which registry is in play is decided by the starter on the classpath, not
 * by anything here.
 * </p>
 *
 * <p>
 * The registry is queried on every resolution rather than cached. A
 * registry's answer is the one thing in the system that is expected to
 * change while the application runs; caching it would pin traffic to an
 * instance that has since been removed, which is precisely the failure
 * discovery exists to prevent. Backends that consider the round trip too
 * costly supply a caching {@link DiscoveryClient} instead, keeping the
 * caching decision with the registry that understands its own staleness.
 * </p>
 *
 * {@snippet :
 *
 * ServiceResolverPort resolver = new DiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());
 *
 * ServiceInstance instance = resolver.resolve("billing");
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceResolverPort
 * @since  0.9.0
 */
public final class DiscoveryClientServiceResolver implements ServiceResolverPort {

    /** The Spring Cloud client the registry is queried through. */
    private final DiscoveryClient discoveryClient;

    /** The strategy choosing between a service's live instances. */
    private final InstanceSelector selector;

    /**
     * Creates a resolver over the given discovery client.
     *
     * @param client           the Spring Cloud discovery client, never
     *                         {@code null}.
     * @param instanceSelector the strategy choosing between a service's
     *                         instances, never {@code null}.
     */
    public DiscoveryClientServiceResolver(final DiscoveryClient client, final InstanceSelector instanceSelector) {

        this.discoveryClient = Objects.requireNonNull(client, "client");
        this.selector = Objects.requireNonNull(instanceSelector, "instanceSelector");
    }

    @Override
    public List<ServiceInstance> instances(final String service) {

        Objects.requireNonNull(service, "service");
        return ServiceInstanceMapper.toNeutral(service, discoveryClient.getInstances(service));
    }

    @Override
    public ServiceInstance resolve(final String service) {

        final @Nullable ServiceInstance chosen = selector.select(instances(service));

        if (chosen == null) {

            throw ServiceUnavailableException.notRegistered(service);
        }
        return chosen;
    }
}
