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

package dev.daymor.ultimanexus.jvm.application.contract.discovery;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * {@link ServiceResolverPort} answering from a fixed, configured set of
 * instances.
 *
 * <p>
 * The framework's default backend, and the reason adding discovery breaks
 * nothing: an application that lists its services under
 * {@code ultima-nexus.http.services.*} resolves through this implementation
 * and behaves exactly as it did before discovery existed. A service may
 * list several base URLs, so static configuration still load-balances
 * across a fixed fleet without a registry.
 * </p>
 *
 * <p>
 * A dynamic backend replaces this one wholesale rather than layering over
 * it. Falling back to static configuration when a registry returns nothing
 * would turn "the service is down" into a call to a stale address, which is
 * harder to diagnose than a clean failure.
 * </p>
 *
 * {@snippet :
 *
 * ServiceResolverPort resolver = new StaticServiceResolver(Map.of("billing", List.of("https://billing.internal")),
 *     new RoundRobinInstanceSelector());
 *
 * ServiceInstance instance = resolver.resolve("billing");
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceResolverPort
 * @since  0.9.0
 */
public final class StaticServiceResolver implements ServiceResolverPort {

    /** The configured instances, keyed by logical service name. */
    private final Map<String, List<ServiceInstance>> instancesByService;

    /** The strategy choosing between a service's configured instances. */
    private final InstanceSelector selector;

    /**
     * Creates a resolver over the configured base URLs.
     *
     * @param baseUrlsByService the base URLs of each logical service, keyed
     *                          by service name, never {@code null}.
     * @param instanceSelector  the strategy choosing between a service's
     *                          instances, never {@code null}.
     */
    public StaticServiceResolver(
        final Map<String, List<String>> baseUrlsByService, final InstanceSelector instanceSelector) {

        Objects.requireNonNull(baseUrlsByService, "baseUrlsByService");
        this.selector = Objects.requireNonNull(instanceSelector, "instanceSelector");
        final Map<String, List<ServiceInstance>> resolved = new LinkedHashMap<>(baseUrlsByService.size());
        baseUrlsByService.forEach((service, baseUrls) -> resolved.put(service, toInstances(service, baseUrls)));
        this.instancesByService = Collections.unmodifiableMap(resolved);
    }

    @Override
    public List<ServiceInstance> instances(final String service) {

        Objects.requireNonNull(service, "service");
        return instancesByService.getOrDefault(service, List.of());
    }

    @Override
    public ServiceInstance resolve(final String service) {

        final List<ServiceInstance> candidates = instances(service);
        final @Nullable ServiceInstance chosen = selector.select(candidates);

        if (chosen == null) {

            throw ServiceUnavailableException.notConfigured(service);
        }
        return chosen;
    }

    private static List<ServiceInstance> toInstances(final String service, final List<String> baseUrls) {

        final List<ServiceInstance> instances = new ArrayList<>(baseUrls.size());

        for (final String baseUrl: baseUrls) {

            instances.add(ServiceInstance.of(service, baseUrl));
        }
        return Collections.unmodifiableList(instances);
    }
}
