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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import com.squareup.javapoet.TypeName;

/**
 * Resolved metadata for one queryable property on a source
 * entity, carrying everything {@link QueryRequestRecordGenerator}
 * and downstream backend-specific specification generators need to
 * emit a typed record component or a static specification method.
 *
 * <p>
 * The {@link #dottedPath()} preserves the path the persistence
 * chain understands ({@code "name"} for top-level scalars,
 * {@code "company.name"} for one-hop relationship traversals,
 * {@code "address.city"} for embeddable leaves,
 * {@code "departments.name"} for relationship-collection element
 * leaves). The {@link #javaType()} is the Java type of the leaf
 * property after path traversal — used to type the record
 * component and the spec-method parameter. The {@link #operators()}
 * set is the resolved operator allowlist for this property (string
 * names of {@link dev.daymor.ultimanexus.jvm.annotation.Operator}
 * values; iteration order preserved for deterministic codegen).
 * The {@link #shapeKind()} drives operator-shape selection — for
 * example, a {@code COLLECTION_ELEMENT} property exposes
 * {@code MEMBER OF} / {@code SIZE(..)} semantics in addition to
 * the per-element scalar operators.
 * </p>
 *
 * @param  dottedPath the dotted property path the persistence
 *                    chain understands.
 * @param  javaType   the Java type of the leaf property after
 *                    relationship / embeddable / collection
 *                    traversal.
 * @param  nullable   whether the source property is annotated
 *                    {@code @Nullable}.
 * @param  operators  the resolved operator allowlist (enum value
 *                    names; iteration order preserved).
 * @param  shapeKind  the property's structural shape — drives
 *                    backend-specific path resolution and operator
 *                    semantics (scalar vs collection vs embeddable
 *                    leaf vs collection-cardinality marker).
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record QueryableProperty(
    String dottedPath, TypeName javaType, boolean nullable, Set<String> operators, ShapeKind shapeKind) {

    /**
     * Canonical constructor performing null validation and
     * defensively copying {@code operators}.
     */
    public QueryableProperty {

        Objects.requireNonNull(dottedPath, "dottedPath");
        Objects.requireNonNull(javaType, "javaType");
        Objects.requireNonNull(operators, "operators");
        Objects.requireNonNull(shapeKind, "shapeKind");
        operators = Collections.unmodifiableSet(new LinkedHashSet<>(operators));
    }

    /**
     * Convenience constructor for plain scalar leaves
     * ({@link ShapeKind#SCALAR}).
     *
     * @param dottedPath the dotted property path.
     * @param javaType   the Java type of the leaf property.
     * @param nullable   whether the property is annotated
     *                   {@code @Nullable}.
     * @param operators  the resolved operator allowlist.
     */
    public QueryableProperty(
        final String dottedPath, final TypeName javaType, final boolean nullable, final Set<String> operators) {

        this(dottedPath, javaType, nullable, operators, ShapeKind.SCALAR);
    }

    /**
     * Structural shape of a queryable property — drives backend
     * path resolution and operator-shape selection.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum ShapeKind {

        /**
         * Plain scalar leaf — top-level property, embeddable leaf,
         * or relationship-traversal leaf reached via chained
         * {@code path.get(member)} calls without any join.
         */
        SCALAR,

        /**
         * Per-element leaf inside a relationship collection or
         * element collection — backend resolves predicates via
         * {@code MEMBER OF} / {@code EXISTS} subqueries against the
         * collection attribute.
         */
        COLLECTION_ELEMENT,

        /**
         * The collection attribute itself — drives cardinality
         * ({@code SIZE_*}) and emptiness ({@code IS_EMPTY} /
         * {@code IS_NOT_EMPTY}) operators on the collection as a
         * whole, plus {@code CONTAINS} / {@code CONTAINS_ALL} for
         * element-collections of basic types.
         */
        COLLECTION_ATTRIBUTE,

        /**
         * Auto-registered leaf reached through an inverse
         * relationship — the target side of a singular or plural
         * relationship declared on another entity. Backends resolve
         * predicates via an {@code EXISTS} subquery correlated on
         * the owner-side relationship column (no JPA bidirectional
         * mapping required).
         *
         * <p>
         * The dotted path takes the form
         * {@code <inversePathName>.<leaf>} where
         * {@code <inversePathName>} is either the owner-declared
         * {@code @Relationship(mappedBy = "...")} value or — when
         * absent — the auto-derived
         * {@code <ownerSimpleName>}lower-case + {@code "s"} suffix
         * (e.g. {@code Department} → {@code departments}). The
         * {@code <leaf>} segment is {@code id} for the always-on
         * registration; deeper scalar leaves are added only when
         * the owning side declared
         * {@code @Filter(inverseTraversable = true)}.
         * </p>
         */
        INVERSE_RELATION
    }
}
