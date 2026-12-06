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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Per-entity registry mapping the field names a request may carry on
 * an ad-hoc projection (the values of {@code ?fields=}) to the
 * dotted JPQL-style select expression and {@code LEFT JOIN}
 * relationship-prefix set the runtime resolver consumes.
 *
 * <p>
 * The registry is built once at codegen time (one
 * {@code {Entity}ProjectionLeafRegistry} class per
 * {@code @Queryable} entity) from the same
 * {@code ProjectionLeafCatalogue} the named-projection codegen
 * uses, so both surfaces — typed projection records and ad-hoc
 * {@code ?fields=} — accept exactly the same field names. At
 * request time the resolver consults the registry by each leaf
 * name; an unknown name produces a 400.
 * </p>
 *
 * <p>
 * Two key points govern the contract:
 * </p>
 * <ul>
 * <li><b>Field-name spelling</b>: dotted form
 * ({@code company.headquarters.name}) and the camelCase-concat form
 * ({@code companyHeadquartersName}) both resolve to the same
 * {@link Registration}. The dotted form is the URL idiom; the
 * camelCase form matches the named-projection record component
 * spelling, so a consumer can swap freely between the two without
 * relearning the field set.</li>
 * <li><b>{@link Registration#selectExpression() Select expression
 * shape}</b>: the dotted JPQL path the runtime resolver passes to
 * {@code ProjectionCriteriaSupport} of the JPA
 * projection module. When the path crosses one or
 * more {@code *ToOne} relationships, the
 * {@link Registration#joinPaths() join-path set} carries every
 * dotted prefix the resolver must open as a
 * {@code jakarta.persistence.criteria.JoinType#LEFT LEFT JOIN}, so
 * rows whose nullable {@code *ToOne} target is {@code null} are
 * preserved in the page.</li>
 * </ul>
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
 * Map<String, ProjectionLeafRegistry.Registration> map = new LinkedHashMap<>();
 * map.put("id", new ProjectionLeafRegistry.Registration("c.id", Set.of()));
 * map.put("name", new ProjectionLeafRegistry.Registration("c.name", Set.of()));
 * map.put("companyName", new ProjectionLeafRegistry.Registration("company.name", Set.of("company")));
 * ProjectionLeafRegistry registry = new ProjectionLeafRegistry(map);
 *
 * ProjectionLeafRegistry.Registration leaf = registry.find("companyName");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ProjectionLeafRegistry {

    /** Path-segment separator used by the dotted spelling. */
    private static final char DOT = '.';

    /** Root-alias head segment stripped from a {@code "c.<...>"} select expression to form the dotted field name. */
    private static final String ROOT_ALIAS = "c";

    /** Field-name → registration for the camelCase-concat (record-component) spelling. Insertion order preserved. */
    private final Map<String, Registration> byCamelName;

    /**
     * Field-name → registration for the dotted spelling
     * ({@code company.headquarters.name}). Built lazily from
     * {@link #byCamelName} when the registry is constructed so
     * lookups by either spelling are O(1).
     */
    private final Map<String, Registration> byDottedName;

    /**
     * Constructs a registry from the supplied
     * camelCase-keyed map.
     *
     * <p>
     * The map is defensively copied with insertion order
     * preserved — generated codegen builds it from a
     * {@link LinkedHashMap}, and the resulting registry must
     * iterate in the same order so error messages and any future
     * diagnostic dumps are deterministic.
     * </p>
     *
     * @param byCamelName the camelCase-concat field-name →
     *                    registration map; never {@code null}.
     */
    public ProjectionLeafRegistry(final Map<String, Registration> byCamelName) {

        Objects.requireNonNull(byCamelName, "byCamelName");
        final Map<String, Registration> camel = new LinkedHashMap<>(byCamelName);
        final Map<String, Registration> dotted = new LinkedHashMap<>(camel.size());

        for (final Registration registration: camel.values()) {

            dotted.put(toDottedFieldName(registration.selectExpression()), registration);
        }
        this.byCamelName = Collections.unmodifiableMap(camel);
        this.byDottedName = Collections.unmodifiableMap(dotted);
    }

    /**
     * Returns the empty registry — useful for entities that
     * declare no projectable leaves (i.e. entities not annotated
     * {@code @Queryable}; the request handler treats this as
     * {@code ?fields=} unsupported).
     *
     * @return the empty registry.
     */
    public static ProjectionLeafRegistry empty() {

        return new ProjectionLeafRegistry(Map.of());
    }

    /**
     * Returns the registration for the given field name, or
     * {@code null} when the name is not in the registry. The
     * lookup tries the camelCase spelling first
     * ({@code companyHeadquartersName}) and falls back to the
     * dotted spelling ({@code company.headquarters.name}).
     *
     * @param  fieldName the field name from {@code ?fields=}
     * @return           the registration, or {@code null} when
     *                   the name is not registered
     */
    public @Nullable Registration find(final String fieldName) {

        final Registration camel = byCamelName.get(fieldName);

        if (camel != null) {

            return camel;
        }
        return byDottedName.get(fieldName);
    }

    /**
     * Returns whether the registry has zero entries.
     *
     * @return {@code true} when the registry is empty.
     */
    public boolean isEmpty() {

        return byCamelName.isEmpty();
    }

    /**
     * Returns the comma-joined list of supported field names —
     * the camelCase spelling for each registered leaf — for
     * inclusion in 400 diagnostics.
     *
     * @return the available names, comma-separated
     */
    public String availableNames() {

        return String.join(", ", byCamelName.keySet());
    }

    /**
     * Resolves a list of {@code ?fields=} values into the
     * {@link Registration registrations} the runtime resolver
     * needs, preserving request order. An unknown field name is
     * reported via the {@link FieldsResolution#unknown()} list so
     * the caller can build a single 400 listing every offender.
     *
     * <p>
     * Duplicate field names in the request collapse to the first
     * occurrence so the response retains stable column ordering.
     * </p>
     *
     * @param  fieldNames the {@code ?fields=} values, in request
     *                    order
     * @return            the resolution; never {@code null}
     */
    public FieldsResolution resolveAll(final List<String> fieldNames) {

        Objects.requireNonNull(fieldNames, "fieldNames");
        final Map<String, Registration> resolved = new LinkedHashMap<>(fieldNames.size());
        final List<String> unknown = new ArrayList<>();

        for (final String fieldName: fieldNames) {

            if (resolved.containsKey(fieldName)) {

                continue;
            }
            final Registration registration = find(fieldName);

            if (registration == null) {

                unknown.add(fieldName);
            } else {

                resolved.put(fieldName, registration);
            }
        }
        return new FieldsResolution(resolved, unknown);
    }

    private static String toDottedFieldName(final String selectExpression) {

        final int firstDot = selectExpression.indexOf(DOT);

        if (firstDot < 0) {

            return selectExpression;
        }

        if (ROOT_ALIAS.equals(selectExpression.substring(0, firstDot))) {

            return selectExpression.substring(firstDot + 1);
        }
        return selectExpression;
    }

    /**
     * Per-leaf metadata required by the runtime resolver: the
     * dotted JPQL select expression and the set of dotted
     * {@code *ToOne} prefixes the path crosses.
     *
     * <p>
     * The {@link #selectExpression() select expression} starts
     * with {@code "c."} when the leaf resolves through the entity
     * root with no joins (id, scalar, embeddable leaf, foreign-key
     * shortcut); it starts with the head relationship name when
     * the leaf walks through one or more {@code *ToOne}
     * relationships. The {@link #joinPaths() join-path set}
     * carries every dotted prefix the runtime helper must open
     * as a {@code jakarta.persistence.criteria.JoinType#LEFT
     * LEFT JOIN} (sorted shortest-first by the helper) — empty
     * when the path is pure-scalar / pure-embeddable.
     * </p>
     *
     * @param  selectExpression the dotted JPQL-style path
     * @param  joinPaths        the dotted {@code *ToOne}
     *                          prefixes the path crosses, in
     *                          declaration order; possibly empty
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record Registration(String selectExpression, Set<String> joinPaths) {

        /**
         * Canonical constructor performing null and blank
         * validation and defensively copying {@code joinPaths}
         * while preserving its insertion order.
         *
         * @param selectExpression the dotted JPQL-style path
         * @param joinPaths        the dotted {@code *ToOne}
         *                         prefixes the path crosses
         */
        public Registration {

            Objects.requireNonNull(selectExpression, "selectExpression");
            Objects.requireNonNull(joinPaths, "joinPaths");

            if (selectExpression.isBlank()) {

                throw new IllegalArgumentException("selectExpression must not be blank");
            }
            joinPaths = Collections.unmodifiableSet(new LinkedHashSet<>(joinPaths));
        }
    }

    /**
     * The outcome of resolving a list of {@code ?fields=} values
     * against a {@link ProjectionLeafRegistry}: the resolved
     * {@link Registration registrations}, keyed by their original
     * request spelling and order-preserving; plus the unknown
     * names so the caller can build a single 400 listing every
     * offender.
     *
     * @param  resolved the field-name → registration map for
     *                  every successfully resolved name; insertion
     *                  order matches the request order; possibly
     *                  empty
     * @param  unknown  the field names from the request that did
     *                  not resolve, in request order; empty when
     *                  every name resolved
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record FieldsResolution(Map<String, Registration> resolved, List<String> unknown) {

        /**
         * Canonical constructor performing null validation and
         * defensively copying both components while preserving
         * insertion order — the resolution may be cached or
         * passed across call sites and must not depend on the
         * caller's continued ownership of the source
         * collections.
         *
         * @param resolved the field-name → registration map
         * @param unknown  the unknown field names
         */
        public FieldsResolution {

            Objects.requireNonNull(resolved, "resolved");
            Objects.requireNonNull(unknown, "unknown");
            resolved = Collections.unmodifiableMap(new LinkedHashMap<>(resolved));
            unknown = Collections.unmodifiableList(new ArrayList<>(unknown));
        }

        /**
         * Returns whether the resolution carries no unknown
         * field names — i.e. every request name was resolved.
         *
         * @return {@code true} when {@link #unknown()} is empty
         */
        public boolean fullyResolved() {

            return unknown.isEmpty();
        }
    }
}
