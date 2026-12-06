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
import java.util.List;
import java.util.Objects;

/**
 * A read-only snapshot of which services the application can currently
 * reach, and through which instances.
 *
 * <p>
 * The neutral model behind the service-registry admin view. Frontend
 * renderers consume this rather than a {@link ServiceResolverPort} directly,
 * so a view holds no discovery logic and the same snapshot renders
 * identically on every renderer.
 * </p>
 *
 * <p>
 * The snapshot is taken on demand rather than cached. A registry view whose
 * whole purpose is showing what is up right now would be actively
 * misleading if it answered from a stale copy.
 * </p>
 *
 * {@snippet :
 *
 * ServiceRegistryView view = ServiceRegistryView.of(resolver, List.of("billing", "logistics"));
 *
 * for (ServiceRegistryView.Entry entry: view.entries()) {
 *
 *     System.out.println(entry.service() + ": " + entry.instanceCount());
 * }
 * }
 *
 * @param  entries one entry per known service, in the order the names were
 *                 supplied.
 * @author         Malcolm Rozé
 * @see            ServiceResolverPort
 * @since          0.9.0
 */
public record ServiceRegistryView(List<Entry> entries) {

    /**
     * Canonical constructor copying the entries defensively while
     * preserving their order.
     *
     * @param entries the per-service entries.
     */
    public ServiceRegistryView {

        Objects.requireNonNull(entries, "entries");
        entries = List.copyOf(entries);
    }

    /**
     * Takes a snapshot of the named services through the given resolver.
     *
     * @param  resolver the active service resolver.
     * @param  services the logical service names to report on.
     * @return          the snapshot, never {@code null}.
     */
    public static ServiceRegistryView of(final ServiceResolverPort resolver, final List<String> services) {

        Objects.requireNonNull(resolver, "resolver");
        Objects.requireNonNull(services, "services");
        final List<Entry> entries = new ArrayList<>(services.size());

        for (final String service: services) {

            entries.add(new Entry(service, resolver.instances(service)));
        }
        return new ServiceRegistryView(Collections.unmodifiableList(entries));
    }

    /**
     * One service's reachability: its name and the instances currently
     * serving it.
     *
     * @param  service   the logical service name.
     * @param  instances the instances currently serving it; empty when the
     *                   service is unreachable.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Entry(String service, List<ServiceInstance> instances) {

        /**
         * Canonical constructor copying the instances defensively while
         * preserving their order.
         *
         * @param service   the logical service name.
         * @param instances the instances serving it.
         */
        public Entry {

            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(instances, "instances");
            instances = List.copyOf(instances);
        }

        /**
         * Returns whether the service has at least one instance to call.
         *
         * @return whether the service is reachable.
         */
        public boolean reachable() {

            return !instances.isEmpty();
        }

        /**
         * Returns how many instances currently serve the service.
         *
         * @return the instance count.
         */
        public int instanceCount() {

            return instances.size();
        }
    }
}
