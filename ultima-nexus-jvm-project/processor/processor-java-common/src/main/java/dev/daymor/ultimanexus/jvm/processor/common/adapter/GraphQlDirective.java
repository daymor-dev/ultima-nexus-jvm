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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;

/**
 * What {@code @ExposeGraphQl} declared about the entity's GraphQL
 * surface.
 *
 * <p>
 * The type name and the carried operations are read once here so that the
 * generators downstream never re-read the annotation mirror. An empty
 * type name means the entity's simple name is used; an empty operation
 * scope means every operation the core enables is published.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlDirective directive = new GraphQlDirective("Order", Set.of(GraphQlOperation.FIND_BY_ID), true);
 *
 * boolean carried = directive.carriesOperation(GraphQlOperation.FIND_BY_ID);
 * }
 *
 * @param  typeName     the GraphQL type name, or empty to use the entity
 *                      name.
 * @param  operations   the published operation scope, or empty for all.
 * @param  subscription whether a change subscription field is published.
 * @author              Malcolm Rozé
 * @see                 AdapterPlan
 * @since               0.9.0
 */
public record GraphQlDirective(String typeName, Set<GraphQlOperation> operations, boolean subscription) {

    /**
     * Canonical constructor copying the operation scope into an
     * iteration-stable, unmodifiable {@link EnumSet}.
     *
     * @param typeName     the GraphQL type name.
     * @param operations   the published operation scope.
     * @param subscription whether a subscription field is published.
     */
    public GraphQlDirective {

        Objects.requireNonNull(typeName, "typeName");

        if (operations.isEmpty()) {

            operations = Collections.unmodifiableSet(EnumSet.noneOf(GraphQlOperation.class));
        } else {

            operations = Collections.unmodifiableSet(EnumSet.copyOf(operations));
        }
    }

    /**
     * Returns the operation scope as an unmodifiable, iteration-stable
     * view that never exposes the stored set.
     *
     * @return the published operations, or empty for all.
     */
    @Override
    public Set<GraphQlOperation> operations() {

        if (operations.isEmpty()) {

            return Set.of();
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(operations));
    }

    /**
     * Returns whether the GraphQL surface publishes the given operation,
     * honouring the {@link #operations()} scope.
     *
     * <p>
     * An empty scope (the default) publishes every operation, so this
     * returns {@code true} for any operation; a non-empty scope publishes
     * only the operations it names.
     * </p>
     *
     * @param  operation the operation to test.
     * @return           {@code true} when the surface publishes it.
     */
    public boolean carriesOperation(final GraphQlOperation operation) {

        return operations.isEmpty() || operations.contains(operation);
    }

    /**
     * Returns the GraphQL type name, falling back to the entity's simple
     * name when the annotation named none.
     *
     * @param  entitySimpleName the entity's simple name.
     * @return                  the GraphQL type name.
     */
    public String resolvedTypeName(final String entitySimpleName) {

        if (typeName.isBlank()) {

            return entitySimpleName;
        }
        return typeName;
    }
}
