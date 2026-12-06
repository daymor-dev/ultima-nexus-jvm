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

package dev.daymor.ultimanexus.jvm.configuration.spring.client;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime configuration for the framework's generated typed clients, bound
 * from {@code ultima-nexus.client.*}.
 *
 * <p>
 * Whether a typed client is generated for an entity is decided by the
 * {@code @GenerateClient} annotation on its source record — these properties
 * govern only the transport backend and the per-service connection details. The
 * {@code @GenerateClient(service = "…")} logical name is the key under
 * {@code services}: its {@code base-url} is where the client's calls go, never a
 * URL hardcoded in the annotation, so the same generated client targets a
 * different host per environment, and its {@code connect-timeout} and
 * {@code read-timeout} bound every call the client makes to it. The {@code RestClient} transport is the
 * default; an alternative transport takes over by declaring its own
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport}.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.client.services.companies.base-url=https://api.internal
 * ultima-nexus.client.services.companies.read-timeout=5s
 * }
 *
 * @param  services the per-service connection details, keyed by the logical
 *                  service name used in {@code @GenerateClient}.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.client")
public record ClientProperties(Map<String, Service> services) {

    /**
     * Canonical constructor applying an empty service map when none is
     * configured and copying it defensively, preserving iteration order.
     *
     * @param services the configured per-service details, or {@code null} for
     *                 none.
     */
    public ClientProperties {

        if (services == null) {

            services = Map.of();
        } else {

            services = Collections.unmodifiableMap(new LinkedHashMap<>(services));
        }
    }

    /**
     * Returns the base URLs keyed by logical service name.
     *
     * @return the service-to-base-URL map, never {@code null}.
     */
    public Map<String, String> baseUrls() {

        final Map<String, String> baseUrls = new LinkedHashMap<>();
        services.forEach((service, details) -> {

            if (details.baseUrl() != null) {

                baseUrls.put(service, details.baseUrl());
            }
        });
        return Collections.unmodifiableMap(baseUrls);
    }

    /**
     * Connection details for a single downstream service.
     *
     * @param  baseUrl        the service base URL; request paths are resolved
     *                        against it.
     * @param  connectTimeout how long establishing a connection to this
     *                        service may take; applied to request/response
     *                        calls and to the change-feed stream.
     * @param  readTimeout    how long a response from this service may take;
     *                        applied to request/response calls, never to the
     *                        long-lived change-feed stream.
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record Service(
        @Nullable String baseUrl, @DefaultValue("2s") Duration connectTimeout,
        @DefaultValue("30s") Duration readTimeout) {}
}
