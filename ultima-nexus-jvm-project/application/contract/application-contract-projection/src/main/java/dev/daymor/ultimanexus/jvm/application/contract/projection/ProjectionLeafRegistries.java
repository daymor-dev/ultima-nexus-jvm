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

package dev.daymor.ultimanexus.jvm.application.contract.projection;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Application-scoped lookup from JPA entity class to its
 * generated {@link ProjectionLeafRegistry}, populated at startup
 * from the {@link ProjectionLeafRegistryHolder} beans Spring
 * discovers in the application context.
 *
 * <p>
 * Acts as the dispatch table the on-the-fly {@code ?fields=}
 * resolver consults when a controller's request handler asks
 * "which leaves does this entity expose?" — every
 * {@code @Queryable} entity contributes one
 * {@link ProjectionLeafRegistryHolder} bean carrying its entity
 * class and the per-entity {@code INSTANCE} constant from the
 * generated {@code {Entity}ProjectionLeafRegistry}; this class
 * collects them all into a single lookup map.
 * </p>
 *
 * <p>
 * Hand-written controllers may inject this directly to perform
 * the lookup themselves; generated controllers receive the
 * resolved registry through their generated wiring.
 * </p>
 *
 * <p>
 * Stateless after construction; thread-safe.
 * </p>
 *
 * {@snippet :
 *
 * ProjectionLeafRegistry registry = projectionLeafRegistries.find(CompanyEntity.class);
 *
 * if (registry == null) {
 *
 *     throw new InvalidInputException("?fields= is not supported for this entity");
 * }
 * ProjectionLeafRegistry.FieldsResolution resolution = registry.resolveAll(fields.fieldNames());
 * }
 *
 * @author Malcolm Rozé
 * @see    ProjectionLeafRegistry
 * @see    ProjectionLeafRegistryHolder
 * @since  0.9.0
 */
public final class ProjectionLeafRegistries {

    /** Entity class → registry, in declaration order (the order Spring discovered the holder beans). */
    private final Map<Class<?>, ProjectionLeafRegistry> registries;

    /**
     * Constructs the lookup from every {@link ProjectionLeafRegistryHolder}
     * bean Spring discovered at startup.
     *
     * <p>
     * When two holders carry the same entity class — typically a
     * symptom of duplicate generated registries on the classpath —
     * the later registration wins; the canonical generation flow
     * never produces duplicates so this is a defensive fallback,
     * not an expected case.
     * </p>
     *
     * @param holders the discovered holder beans; never
     *                {@code null}, may be empty.
     */
    public ProjectionLeafRegistries(final List<ProjectionLeafRegistryHolder<?>> holders) {

        Objects.requireNonNull(holders, "holders");
        final Map<Class<?>, ProjectionLeafRegistry> map = new LinkedHashMap<>(holders.size());

        for (final ProjectionLeafRegistryHolder<?> holder: holders) {

            map.put(holder.entityClass(), holder.registry());
        }
        this.registries = Collections.unmodifiableMap(map);
    }

    /**
     * Returns an empty registries instance — useful in tests
     * that do not exercise any {@code @Queryable} entity.
     *
     * @return the empty instance.
     */
    public static ProjectionLeafRegistries empty() {

        return new ProjectionLeafRegistries(List.of());
    }

    /**
     * Returns the registry for the given entity class, or
     * {@code null} when no holder bean was registered for it
     * (i.e. the entity does not declare {@code @Queryable},
     * so {@code ?fields=} is not supported on its endpoints).
     *
     * @param  entityClass the JPA entity class.
     * @return             the registry, or {@code null} when no
     *                     registry is registered for this entity.
     */
    public @Nullable ProjectionLeafRegistry find(final Class<?> entityClass) {

        return registries.get(entityClass);
    }

    /**
     * Returns whether at least one holder bean was registered.
     *
     * @return {@code true} when no entity is wired for
     *         {@code ?fields=}.
     */
    public boolean isEmpty() {

        return registries.isEmpty();
    }
}
