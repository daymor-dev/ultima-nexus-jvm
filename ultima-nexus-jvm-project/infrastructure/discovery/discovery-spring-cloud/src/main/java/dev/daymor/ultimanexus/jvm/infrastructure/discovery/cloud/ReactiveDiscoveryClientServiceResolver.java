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
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.InstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceUnavailableException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * {@link ReactiveServiceResolverPort} backed by a Spring Cloud
 * {@link ReactiveDiscoveryClient}.
 *
 * <p>
 * The reactive peer of {@link DiscoveryClientServiceResolver}. Querying a
 * registry is a network round trip, so on the reactive stack it must stay
 * inside the reactive chain rather than block an event-loop thread — which
 * is why this resolver exists at all instead of wrapping the blocking one.
 * </p>
 *
 * <p>
 * The Reactor publisher is bridged to {@link Flow.Publisher} only at the
 * very end, so the whole resolution composes in Reactor and no Reactor type
 * reaches the application's reactive ports.
 * </p>
 *
 * <p>
 * The registry call is wrapped in {@code Mono.defer} so it happens on
 * subscription rather than while the chain is being assembled. Without it
 * the lookup would run the moment a caller asked for the publisher — before
 * any subscriber existed — which both queries the registry for a call that
 * may never be made and puts the network round trip on whichever thread
 * assembled the chain, typically an event loop.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveServiceResolverPort resolver
 *     = new ReactiveDiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());
 *
 * Flow.Publisher<ServiceInstance> instance = resolver.resolve("billing");
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceResolverPort
 * @since  0.9.0
 */
public final class ReactiveDiscoveryClientServiceResolver implements ReactiveServiceResolverPort {

    /** The Spring Cloud reactive client the registry is queried through. */
    private final ReactiveDiscoveryClient discoveryClient;

    /** The strategy choosing between a service's live instances. */
    private final InstanceSelector selector;

    /**
     * Creates a reactive resolver over the given discovery client.
     *
     * @param client           the Spring Cloud reactive discovery client,
     *                         never {@code null}.
     * @param instanceSelector the strategy choosing between a service's
     *                         instances, never {@code null}.
     */
    public ReactiveDiscoveryClientServiceResolver(
        final ReactiveDiscoveryClient client, final InstanceSelector instanceSelector) {

        this.discoveryClient = Objects.requireNonNull(client, "client");
        this.selector = Objects.requireNonNull(instanceSelector, "instanceSelector");
    }

    @Override
    public Flow.Publisher<List<ServiceInstance>> instances(final String service) {

        return ReactorFlow.toFlow(neutralInstances(service));
    }

    @Override
    public Flow.Publisher<ServiceInstance> resolve(final String service) {

        return ReactorFlow.toFlow(neutralInstances(service).flatMap(candidates -> {

            final @Nullable ServiceInstance chosen = selector.select(candidates);

            if (chosen == null) {

                return Mono.error(ServiceUnavailableException.notRegistered(service));
            }
            return Mono.just(chosen);
        }));
    }

    private Mono<List<ServiceInstance>> neutralInstances(final String service) {

        Objects.requireNonNull(service, "service");
        return Mono.defer(() -> discoveryClient.getInstances(service)
            .collectList()
            .map(instances -> ServiceInstanceMapper.toNeutral(service, instances)));
    }
}
