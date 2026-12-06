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

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * One inverse relationship pointing at a target entity, resolved from a
 * language-neutral source model.
 *
 * <p>
 * The owner is carried as a declaration rather than a name because downstream
 * codegen walks its properties, derives its generated class name, and resolves
 * its identifier type from it.
 * </p>
 *
 * {@snippet :
 *
 * SourceInverseRelationship inverse = new SourceInverseRelationship(ownerType, "company", "companies",
 *     SourceInverseRelationship.Cardinality.MANY_TO_ONE, false, true);
 * }
 *
 * @param  ownerSource        the type declaring the owning-side relationship
 * @param  ownerFieldName     the owning-side field name
 * @param  inversePathName    the resolved path name on the target's filter
 *                            request
 * @param  cardinality        the cardinality from the owner's perspective
 * @param  inverseTraversable whether deep traversal was opted into
 * @param  inverseRegister    whether inverse registration stayed enabled
 * @author                    Malcolm Rozé
 * @since                     0.9.0
 */
public record SourceInverseRelationship(
    SourceType ownerSource, String ownerFieldName, String inversePathName, Cardinality cardinality,
    boolean inverseTraversable, boolean inverseRegister) {

    /** The entity-level query annotation. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The {@code @Queryable} attribute switching the filtered read on. */
    private static final String FILTERABLE_ATTR = "filterable";

    /**
     * Canonical constructor performing null and blank validation.
     */
    public SourceInverseRelationship {

        Objects.requireNonNull(ownerSource, "ownerSource");
        Objects.requireNonNull(ownerFieldName, "ownerFieldName");
        Objects.requireNonNull(inversePathName, "inversePathName");
        Objects.requireNonNull(cardinality, "cardinality");

        if (ownerFieldName.isBlank()) {

            throw new IllegalArgumentException("ownerFieldName must not be blank");
        }

        if (inversePathName.isBlank()) {

            throw new IllegalArgumentException("inversePathName must not be blank");
        }
    }

    /**
     * Returns whether the owning entity serves a filtered read, the read a filter reaching through this inverse path
     * asks of it on the stores that look the owning rows up.
     *
     * {@snippet :
     *
     * boolean lookedUp = inverse.ownerFilterable();
     * }
     *
     * @return {@code true} when the owner is {@code @Queryable(filterable = true)}
     */
    public boolean ownerFilterable() {

        return ownerSource.annotation(QUERYABLE_FQN)
            .flatMap(queryable -> queryable.booleanValue(FILTERABLE_ATTR))
            .orElse(Boolean.FALSE);
    }

    /**
     * Relationship cardinality seen from the owning side.
     *
     * <p>
     * The framework repeats the four shapes here rather than reusing a
     * persistence-backend descriptor, so this package stays free of any
     * coupling on how a particular backend spells them.
     * </p>
     *
     * {@snippet :
     *
     * boolean plural = cardinality == SourceInverseRelationship.Cardinality.ONE_TO_MANY;
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Cardinality {

        /** Many children referencing one parent. */
        MANY_TO_ONE,

        /** A single paired association. */
        ONE_TO_ONE,

        /** A join-table association. */
        MANY_TO_MANY,

        /** One parent referencing many children. */
        ONE_TO_MANY
    }
}
