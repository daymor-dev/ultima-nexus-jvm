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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A static-accessor registry letting Spring Data repository
 * fragments reach the per-entity {@link PatchApplier} bean — the
 * {@code @Component} the code generator emits for an entity that
 * carries a partial-update surface.
 *
 * <p>
 * Spring Data repositories are interfaces and cannot use
 * constructor injection, so the predicate-driven PATCH fragment
 * ({@code RepositoryPatchFiltered}) cannot inject the applier
 * directly. The registry mirrors the pattern used by
 * {@code FilteredWriteExecutorHolder} / {@code AggregateExecutorHolder}:
 * the generated {@code {Entity}PatchApplier} {@code @Component}
 * registers itself keyed by the {@code {Entity}Entity.class}
 * literal at construction time, and the generated
 * {@code {Entity}Repository} overrides {@code patchApplier()} with
 * a {@link #forEntity(Class)} lookup. Spring instantiates the
 * {@code @Component} eagerly enough that the lookup always
 * succeeds by the time a request issues a filtered PATCH.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RepositoryPatchFiltered
 * @see    FilteredWriteExecutorHolder
 * @since  0.9.0
 */
public final class PatchApplierHolder {

    /** Per-entity registry of constructed appliers, keyed by the entity {@code Class} literal. */
    private static final Map<Class<?>, PatchApplier<?>> APPLIERS = new ConcurrentHashMap<>();

    /** {@code requireNonNull} message for the entity-class argument. */
    private static final String ENTITY_CLASS = "entityClass";

    private PatchApplierHolder() {

        // Not instantiable
    }

    /**
     * Registers the per-entity {@link PatchApplier}. The generated
     * {@code {Entity}PatchApplier} {@code @Component} calls this
     * from its constructor.
     *
     * @param <E>         The entity type.
     * @param entityClass The entity {@code Class} literal the
     *                    applier targets; never {@code null}.
     * @param applier     The constructed applier; never
     *                    {@code null}.
     */
    public static <E extends Identifiable<?>> void register(final Class<E> entityClass, final PatchApplier<E> applier) {

        APPLIERS.put(Objects.requireNonNull(entityClass, ENTITY_CLASS), Objects.requireNonNull(applier, "applier"));
    }

    /**
     * Returns the registered {@link PatchApplier} for
     * {@code entityClass}.
     *
     * @param  <E>                   The entity type.
     * @param  entityClass           The entity {@code Class}
     *                               literal; never {@code null}.
     * @return                       The applier registered for the
     *                               entity.
     * @throws IllegalStateException When no applier is registered —
     *                               ensure the generated
     *                               {@code {Entity}PatchApplier}
     *                               bean is on the classpath and
     *                               instantiated.
     */
    @SuppressWarnings("unchecked")
    public static <E extends Identifiable<?>> PatchApplier<E> forEntity(final Class<E> entityClass) {

        final PatchApplier<?> applier = APPLIERS.get(Objects.requireNonNull(entityClass, ENTITY_CLASS));

        if (applier == null) {

            throw new IllegalStateException("No PatchApplier registered for "
                + entityClass.getName()
                + " — ensure the generated "
                + entityClass.getSimpleName()
                + "PatchApplier @Component is on the classpath and instantiated");
        }
        return (PatchApplier<E>) applier;
    }
}
