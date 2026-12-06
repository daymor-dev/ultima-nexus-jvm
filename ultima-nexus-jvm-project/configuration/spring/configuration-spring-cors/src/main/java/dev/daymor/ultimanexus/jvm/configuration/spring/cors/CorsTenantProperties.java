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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Per-tenant CORS configuration, bound from
 * {@code ultima-nexus.cors.tenant.*}.
 *
 * <p>
 * When {@link #enabled()} is {@code true} and a {@code TenantContext}
 * bean is present, the framework resolves the allowed origins from the
 * current tenant rather than the application-wide
 * {@code ultima-nexus.cors.allowed-origins}, confining each tenant's
 * browser clients to that tenant's own origins. The {@link #origins()}
 * map is the built-in static source — {@code
 * ultima-nexus.cors.tenant.origins.<tenant> = https://a, https://b}; an
 * application whose tenant origins live in a database or a tenant
 * registry supplies its own {@code TenantCorsOriginResolver} bean
 * instead.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.cors.tenant.enabled              = true
 * ultima-nexus.cors.tenant.origins.acme         = https://acme.example.com
 * ultima-nexus.cors.tenant.origins.globex       = https://globex.example.com
 * }
 *
 * @param  enabled Whether per-tenant origin resolution is active.
 *                 Default {@code false}: the application-wide origin
 *                 list applies to every request.
 * @param  origins Static tenant-id to allowed-origins map consulted by
 *                 the built-in resolver. Empty by default.
 * @author         Malcolm Rozé
 * @see            TenantAwareCorsConfigurationSource
 * @since          0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.cors.tenant")
public record CorsTenantProperties(boolean enabled, @Nullable Map<String, List<String>> origins) {

    /**
     * Compact constructor defensively copying the per-tenant origin map
     * into an order-preserving immutable view.
     */
    public CorsTenantProperties {

        origins = copyOrigins(origins);
    }

    private static Map<String, List<String>> copyOrigins(final @Nullable Map<String, List<String>> source) {

        if (source == null || source.isEmpty()) {

            return Map.of();
        }

        final Map<String, List<String>> copy = new LinkedHashMap<>(source.size());

        for (final Map.Entry<String, List<String>> entry: source.entrySet()) {

            copy.put(entry.getKey(), List.copyOf(entry.getValue()));
        }

        return Collections.unmodifiableMap(copy);
    }
}
