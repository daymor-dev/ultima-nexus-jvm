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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Per-entity registry mapping inverse-relationship path names
 * (e.g. {@code "tasks"} on a {@code Project} filter request) to
 * the metadata required to compile that path into a JPA
 * {@code EXISTS (...)} subquery against the owning-side entity.
 *
 * <p>
 * The registry is built once at codegen time (one
 * {@code {Entity}InverseRegistry} class per filtered entity) and
 * passed into {@link FilterSpecificationBuilder}. At render time,
 * {@link CriterionPredicateFactory} consults the registry by the
 * first dotted-path segment of each criterion: a hit means the
 * path is an inverse and must be compiled to an {@code EXISTS}
 * subquery rooted at the owner entity, correlated back to the
 * target entity via the owner's
 * {@link Registration#ownerFieldName() owner-side relationship
 * field}; a miss falls through to the existing forward-path
 * rendering (scalar / embeddable / forward
 * {@code @ManyToOne.id} / forward collection).
 * </p>
 *
 * <p>
 * Registries are immutable, hold no runtime state, and are
 * instance-shared across every request — generated registries
 * expose them as {@code public static final} constants. The
 * registry has no Spring context coupling; it does not need to
 * be a bean.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, InverseRelationshipRegistry.Registration> map = new LinkedHashMap<>();
 * map.put("tasks", new InverseRelationshipRegistry.Registration(TaskEntity.class, "project"));
 * InverseRelationshipRegistry registry = new InverseRelationshipRegistry(map);
 *
 * FilterSpecificationBuilder<ProjectEntity> builder = new FilterSpecificationBuilder<>(registry);
 * Specification<ProjectEntity> spec = builder.build(filter, customSpec, order);
 * }
 *
 * @author Malcolm Rozé
 * @see    FilterSpecificationBuilder
 * @see    CriterionPredicateFactory
 * @since  0.9.0
 */
public final class InverseRelationshipRegistry {

    /** Path name → owner-side registration. Order preserved by insertion. */
    private final Map<String, Registration> byPath;

    /**
     * Constructs a registry from the supplied map.
     *
     * <p>
     * The map is defensively copied with insertion order
     * preserved — generated codegen builds it from a {@code
     * LinkedHashMap}, and the resulting registry must iterate in
     * the same order so error messages and any future
     * diagnostic dumps are deterministic.
     * </p>
     *
     * @param byPath the path-name → registration map; never
     *               {@code null}.
     */
    public InverseRelationshipRegistry(final Map<String, Registration> byPath) {

        Objects.requireNonNull(byPath, "byPath");
        this.byPath = Collections.unmodifiableMap(new LinkedHashMap<>(byPath));
    }

    /**
     * Returns the empty registry — useful for entities that
     * declare no inverse-side filter paths.
     *
     * @return the empty registry.
     */
    public static InverseRelationshipRegistry empty() {

        return new InverseRelationshipRegistry(Map.of());
    }

    /**
     * Returns the registration for the given inverse path name,
     * or {@code null} when the name is not in the registry.
     *
     * <p>
     * The renderer calls this with the first dotted-path segment
     * of an inbound criterion: a non-{@code null} return means
     * the criterion targets an inverse relationship and must
     * compile to an {@code EXISTS} subquery; {@code null} means
     * the path is a forward path and falls through to the
     * existing rendering.
     * </p>
     *
     * @param  pathName the first dotted-path segment of the
     *                  criterion's field expression.
     * @return          the registration, or {@code null} when the
     *                  path is not registered as an inverse.
     */
    public @Nullable Registration find(final String pathName) {

        return byPath.get(pathName);
    }

    /**
     * Returns whether the registry has zero entries.
     *
     * @return {@code true} when the registry is empty.
     */
    public boolean isEmpty() {

        return byPath.isEmpty();
    }

    /**
     * Owner-side metadata required to compile an inverse-path
     * criterion to an {@code EXISTS} subquery.
     *
     * <p>
     * The {@link #ownerEntityClass()} is the JPA entity class
     * that owns the relationship — the subquery's root. The
     * {@link #ownerFieldName()} is the field on that entity
     * carrying the {@code @ManyToOne} (or {@code @ManyToMany}
     * collection) reference back at the target — the correlation
     * column the {@code WHERE} clause equates with the outer
     * query's root.
     * </p>
     *
     * @param  ownerEntityClass the owning-side JPA entity class.
     * @param  ownerFieldName   the owning-side field name
     *                          declaring the relationship back at
     *                          the target.
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record Registration(Class<?> ownerEntityClass, String ownerFieldName) {

        /**
         * Canonical constructor performing null and blank
         * validation.
         *
         * @param ownerEntityClass the owning-side JPA entity class.
         * @param ownerFieldName   the owning-side field name
         *                         declaring the relationship back
         *                         at the target.
         */
        public Registration {

            Objects.requireNonNull(ownerEntityClass, "ownerEntityClass");
            Objects.requireNonNull(ownerFieldName, "ownerFieldName");

            if (ownerFieldName.isBlank()) {

                throw new IllegalArgumentException("ownerFieldName must not be blank");
            }
        }
    }
}
