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
import java.util.Objects;
import java.util.Optional;

/**
 * The framework's built-in {@link TenantCorsOriginResolver}, backed by
 * the static {@code ultima-nexus.cors.tenant.origins} property map.
 *
 * <p>
 * Sufficient for deployments whose tenant origins are known at
 * configuration time. An application with a dynamic origin source
 * (a database, a tenant registry) replaces this with its own resolver
 * bean.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantCorsOriginResolver
 * @since  0.9.0
 */
public final class PropertiesTenantCorsOriginResolver implements TenantCorsOriginResolver {

    /** Immutable per-tenant origin map keyed by tenant id. */
    private final Map<String, List<String>> originsByTenant;

    /**
     * Creates a resolver over the static per-tenant origin map.
     *
     * @param originsByTenant tenant id to allowed-origins map.
     */
    public PropertiesTenantCorsOriginResolver(final Map<String, List<String>> originsByTenant) {

        Objects.requireNonNull(originsByTenant, "originsByTenant");

        final Map<String, List<String>> copy = new LinkedHashMap<>(originsByTenant.size());

        for (final Map.Entry<String, List<String>> entry: originsByTenant.entrySet()) {

            copy.put(entry.getKey(), List.copyOf(entry.getValue()));
        }

        this.originsByTenant = Collections.unmodifiableMap(copy);
    }

    @Override
    public Optional<List<String>> originsFor(final String tenant) {

        return Optional.ofNullable(originsByTenant.get(tenant));
    }
}
