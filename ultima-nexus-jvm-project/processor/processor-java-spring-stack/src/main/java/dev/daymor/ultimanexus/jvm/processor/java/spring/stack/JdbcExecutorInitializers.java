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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

/**
 * Emits the statements that build the query and aggregate executors of a generated Spring Data JDBC output adapter.
 *
 * <p>
 * The two executors share what narrows the rows they read — the soft-delete restriction, the tenant, and the
 * relationships a filter path may start at — so the statements are written together. An entity whose filter paths
 * start at no relationship gets the plain executors; one that does gets them told how to resolve those paths through
 * the related entity's output port.
 * </p>
 *
 * {@snippet :
 *
 * JdbcExecutorInitializers executors = new JdbcExecutorInitializers(trash, tenancy, relationships);
 *
 * builder.addStatement(executors.query(entityType));
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class JdbcExecutorInitializers {

    /** The adapter's template field. */
    private static final String TEMPLATE_FIELD = "template";

    /** The adapter's named-parameter operations field. */
    private static final String JDBC_FIELD = "jdbcOperations";

    /** The supplier of the mapping metadata the executors read column names from. */
    private static final String MAPPED_ENTITY
        = "() -> $N.getConverter().getMappingContext().getRequiredPersistentEntity($T.class)";

    /** The opening of the query executor's construction, up to the mapped-entity supplier. */
    private static final String NEW_QUERY_EXECUTOR = "this.$N = new $T<>($N, $N, " + MAPPED_ENTITY;

    /** The closing of an aggregate executor's construction: the tenant confinement and the relationships. */
    private static final String CONFINED_AND_RESOLVING = ")$L$L";

    /** The adapter's query-executor field. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The adapter's aggregate-executor field. */
    private static final String AGGREGATE_EXECUTOR_FIELD = "aggregateExecutor";

    /** The soft-delete restriction of the entity. */
    private final JdbcSoftDeleteEmitter trash;

    /** The tenant confinement of the entity. */
    private final JdbcTenantScope tenancy;

    /** The relationships a filter path may start at. */
    private final RelationalRelationships relationships;

    JdbcExecutorInitializers(
        final JdbcSoftDeleteEmitter softDelete, final JdbcTenantScope tenantScope,
        final RelationalRelationships related) {

        this.trash = softDelete;
        this.tenancy = tenantScope;
        this.relationships = related;
    }

    /**
     * Returns the statement assigning the query executor.
     *
     * @param  entityType the stored entity type.
     * @return            the assignment.
     */
    CodeBlock query(final ClassName entityType) {

        if (relationships.isEmpty()) {

            return CodeBlock.of(NEW_QUERY_EXECUTOR + ", $T.class$L)", EXECUTOR_FIELD,
                JdbcStackClassNames.JDBC_QUERY_EXECUTOR, TEMPLATE_FIELD, JDBC_FIELD, TEMPLATE_FIELD, entityType,
                entityType, trash.standing());
        }
        final CodeBlock standing;

        if (trash.applies()) {

            standing = CodeBlock.of("$T.visible()", JdbcStackClassNames.JDBC_SOFT_DELETE);
        } else {

            standing = CodeBlock.of("$T.empty()", JdbcStackClassNames.CRITERIA);
        }
        return CodeBlock.of(NEW_QUERY_EXECUTOR + ", $T.class, $L, $L, $L)", EXECUTOR_FIELD,
            JdbcStackClassNames.JDBC_QUERY_EXECUTOR, TEMPLATE_FIELD, JDBC_FIELD, TEMPLATE_FIELD, entityType, entityType,
            standing, relationships.registry(), lookups());
    }

    /**
     * Returns the statement assigning the aggregate executor.
     *
     * @param  entityType the stored entity type.
     * @return            the assignment.
     */
    CodeBlock aggregate(final ClassName entityType) {

        final CodeBlock resolving;

        if (relationships.isEmpty()) {

            resolving = CodeBlock.of("");
        } else {

            resolving = CodeBlock.of(".resolving($L, $L)", relationships.registry(), lookups());
        }

        if (trash.applies()) {

            return CodeBlock.of("this.$N = $T.confinedToVisible($N, " + MAPPED_ENTITY + CONFINED_AND_RESOLVING,
                AGGREGATE_EXECUTOR_FIELD, JdbcStackClassNames.JDBC_AGGREGATE_EXECUTOR, JDBC_FIELD, TEMPLATE_FIELD,
                entityType, tenancy.confinedTo(), resolving);
        }
        return CodeBlock.of("this.$N = new $T($N, " + MAPPED_ENTITY + CONFINED_AND_RESOLVING, AGGREGATE_EXECUTOR_FIELD,
            JdbcStackClassNames.JDBC_AGGREGATE_EXECUTOR, JDBC_FIELD, TEMPLATE_FIELD, entityType, tenancy.confinedTo(),
            resolving);
    }

    private CodeBlock lookups() {

        return CodeBlock.of("$T.of($N, $L)", JdbcStackClassNames.JDBC_RELATIONSHIP_LOOKUPS, JDBC_FIELD,
            relationships.relatedRows(RelationalRelationships.PORT_RELATED_ROWS));
    }
}
