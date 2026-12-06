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

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;

// Vendor type-name collision: the framework's ServiceInstance is imported; Spring
// Cloud's org.springframework.cloud.client.ServiceInstance is referenced by FQN.

/**
 * Translates Spring Cloud's {@code ServiceInstance} into the framework's
 * vendor-neutral {@link ServiceInstance}.
 *
 * <p>
 * The single place a Spring Cloud type is converted, so the registry's
 * representation never reaches the application layer. Each instance's
 * {@code uri} becomes the neutral base URL, and the registry's metadata
 * travels across unchanged so a caller can inspect zone or health detail
 * without the contract growing a field per registry.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ServiceInstance
 * @since  0.9.0
 */
final class ServiceInstanceMapper {

    private ServiceInstanceMapper() {

        // Not instantiable
    }

    /**
     * Maps the registry's instances into neutral instances, skipping any
     * that expose no usable URI.
     *
     * @param  service   the logical service name being resolved.
     * @param  instances the registry-supplied instances, possibly
     *                   {@code null}.
     * @return           the neutral instances, never {@code null}.
     */
    static List<ServiceInstance> toNeutral(
        final String service,
        final @Nullable List<? extends org.springframework.cloud.client.ServiceInstance> instances) {

        if (instances == null || instances.isEmpty()) {

            return List.of();
        }
        final List<ServiceInstance> neutral = new ArrayList<>(instances.size());

        for (final org.springframework.cloud.client.ServiceInstance instance: instances) {

            final @Nullable ServiceInstance mapped = toNeutral(service, instance);

            if (mapped != null) {

                neutral.add(mapped);
            }
        }
        return Collections.unmodifiableList(neutral);
    }

    private static @Nullable ServiceInstance toNeutral(
        final String service, final org.springframework.cloud.client.ServiceInstance instance) {

        final @Nullable URI uri = instance.getUri();

        if (uri == null) {

            return null;
        }
        return new ServiceInstance(service, instanceIdOf(instance, uri), uri.toString(), metadataOf(instance));
    }

    private static String instanceIdOf(final org.springframework.cloud.client.ServiceInstance instance, final URI uri) {

        final @Nullable String instanceId = instance.getInstanceId();

        if (instanceId == null) {

            return uri.toString();
        }
        return instanceId;
    }

    private static Map<String, String> metadataOf(final org.springframework.cloud.client.ServiceInstance instance) {

        final @Nullable Map<String, String> metadata = instance.getMetadata();

        if (metadata == null) {

            return Map.of();
        }
        return metadata;
    }
}
