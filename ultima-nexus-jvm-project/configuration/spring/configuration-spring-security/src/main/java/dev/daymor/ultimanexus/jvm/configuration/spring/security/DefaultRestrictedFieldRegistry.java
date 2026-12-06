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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.security.EnumerableRestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistryContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;

/**
 * Default {@link RestrictedFieldRegistry} implementation that
 * collects every {@link RestrictedFieldRegistryContribution} bean
 * on the application context at startup and merges their
 * contributions into a single immutable lookup table.
 *
 * <p>
 * Contributions are merged in the order Spring injects them; when
 * two contributions advertise the same {@code (dtoType, fieldName)}
 * pair the later contribution wins (the framework's generated
 * contributions are deterministic, so this only matters when an
 * application overrides a generated entry by hand).
 * </p>
 *
 * <p>
 * Implements {@link EnumerableRestrictedFieldRegistry} so per-class
 * adapters (e.g. DSL-JSON) can walk every restricted DTO at startup
 * to pre-resolve and wrap the engine's per-class converter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DefaultRestrictedFieldRegistry implements EnumerableRestrictedFieldRegistry {

    /** The immutable per-DTO-class registry built at construction. */
    private final Map<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> perDto;

    /**
     * Builds the registry by merging every contribution.
     *
     * @param contributions every {@link RestrictedFieldRegistryContribution}
     *                      bean on the application context (may be
     *                      empty).
     */
    public DefaultRestrictedFieldRegistry(final List<RestrictedFieldRegistryContribution> contributions) {

        final Map<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> aggregate = new HashMap<>();

        for (final RestrictedFieldRegistryContribution contribution: contributions) {

            for (final Map.Entry<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> entry: contribution.contribute()
                .entrySet()) {

                aggregate.merge(entry.getKey(), Map.copyOf(entry.getValue()), DefaultRestrictedFieldRegistry::merge);
            }
        }
        this.perDto = Map.copyOf(aggregate);
    }

    @Override
    public Map<String, RuntimeRestrictedFieldConfig> forDto(final Class<?> dtoType) {

        return perDto.getOrDefault(dtoType, Map.of());
    }

    @Override
    public Iterable<Map.Entry<Class<?>, Map<String, RuntimeRestrictedFieldConfig>>> allEntries() {

        return perDto.entrySet();
    }

    private static Map<String, RuntimeRestrictedFieldConfig> merge(
        final Map<String, RuntimeRestrictedFieldConfig> existing,
        final Map<String, RuntimeRestrictedFieldConfig> incoming) {

        final Map<String, RuntimeRestrictedFieldConfig> merged = new HashMap<>(existing);
        merged.putAll(incoming);
        return Map.copyOf(merged);
    }
}
