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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Map;

/**
 * Optional extension of {@link RestrictedFieldRegistry} for
 * implementations that can enumerate every DTO class they know
 * about.
 *
 * <p>
 * Required by serializer adapters whose extension model is
 * per-class rather than per-property — most notably DSL-JSON, whose
 * runtime engine builds one
 * {@code com.dslplatform.json.JsonWriter.WriteObject} per type and
 * exposes no per-field interception hook. Such adapters walk every
 * restricted DTO at startup, resolve its runtime writer, and
 * register a wrapping writer that consults the per-field config on
 * each call.
 * </p>
 *
 * <p>
 * Adapters tolerant of late binding (e.g. Jackson, whose modifiers
 * fire on first use of a type) do not need enumeration and consume
 * the base {@link RestrictedFieldRegistry} contract directly.
 * Implementations that cache or proxy other registries are free to
 * implement only the base interface.
 * </p>
 *
 * {@snippet :
 *
 * RestrictedFieldRegistry registry = injectedBean;
 *
 * if (registry instanceof final EnumerableRestrictedFieldRegistry enumerable) {
 *
 *     for (final var entry: enumerable.allEntries()) {
 *
 *         installWrapperFor(entry.getKey(), entry.getValue());
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RestrictedFieldRegistry
 * @since  0.9.0
 */
public interface EnumerableRestrictedFieldRegistry extends RestrictedFieldRegistry {

    /**
     * Returns every (DTO class, per-field config) entry the
     * registry currently holds. The returned iterable is a snapshot
     * — concurrent modifications to the registry must not be
     * observable on a previously returned iterable.
     *
     * @return every restricted-DTO entry the registry knows about
     */
    Iterable<Map.Entry<Class<?>, Map<String, RuntimeRestrictedFieldConfig>>> allEntries();
}
