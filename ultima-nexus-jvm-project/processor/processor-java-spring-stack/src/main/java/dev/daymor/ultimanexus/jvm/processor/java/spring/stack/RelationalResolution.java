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
import com.squareup.javapoet.MethodSpec;

/**
 * Emits how a generated jOOQ or R2DBC output adapter hands its query executor the relationships a filter path may
 * start at.
 *
 * <p>
 * The two stores take them differently — the jOOQ executor through a {@code .resolving(...)} call after its
 * construction, the reactive one as a constructor argument — so each has its own emission over the same
 * {@link RelationalRelationships}. Both add the related entities' ports to the adapter's constructor, because the
 * emitted expression names them.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock resolving = RelationalResolution.jooq(relationships, constructor, "dsl");
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalRelationships
 * @since  0.9.0
 */
final class RelationalResolution {

    /** The framework's jOOQ persistence runtime package. */
    private static final String JOOQ_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.jooq";

    /** The relationships a jOOQ filter path may start at, with the lookups that resolve them. */
    private static final ClassName JOOQ_RELATIONSHIPS = ClassName.get(JOOQ_PACKAGE, "JooqRelationships");

    /** The lookups of the related rows and the owners reaching them in jOOQ. */
    private static final ClassName JOOQ_RELATIONSHIP_LOOKUPS = ClassName.get(JOOQ_PACKAGE, "JooqRelationshipLookups");

    /** The relationships a reactive filter path may start at, with the lookups of their related rows. */
    private static final ClassName R2DBC_RELATIONSHIPS
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.r2dbc", "R2dbcRelationships");

    /** Spring Data's criteria, the standing restriction of an executor. */
    private static final ClassName CRITERIA
        = ClassName.get("org.springframework.data.relational.core.query", "Criteria");

    private RelationalResolution() {

        // Not instantiable
    }

    /**
     * Returns the call giving a jOOQ query executor the relationships it resolves paths through, and adds the
     * related ports to the adapter's constructor.
     *
     * @param  relationships the relationships a filter path may start at.
     * @param  constructor   the adapter's constructor, which receives the related ports.
     * @param  dslField      the adapter's {@code DSLContext} field.
     * @return               {@code .resolving(JooqRelationships.of(...))}, empty when no relationship is registered.
     */
    static CodeBlock jooq(
        final RelationalRelationships relationships, final MethodSpec.Builder constructor, final String dslField) {

        relationships.addProviders(constructor);

        if (relationships.isEmpty()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".resolving($T.of($L, $T.of($N, $L)))", JOOQ_RELATIONSHIPS, relationships.registry(),
            JOOQ_RELATIONSHIP_LOOKUPS, dslField, relationships.relatedRows(RelationalRelationships.PORT_RELATED_ROWS));
    }

    /**
     * Returns the trailing constructor arguments of a reactive executor — its standing criteria and, when
     * relationships are registered, how they are resolved — and adds the related ports to the adapter's constructor.
     *
     * @param  relationships the relationships a filter path may start at.
     * @param  constructor   the adapter's constructor, which receives the related ports.
     * @param  standing      the standing-criteria argument of a soft-deleting entity, with its leading comma, or
     *                       empty.
     * @return               the arguments, with their leading comma, or empty when there is neither.
     */
    static CodeBlock r2dbc(
        final RelationalRelationships relationships, final MethodSpec.Builder constructor, final CodeBlock standing) {

        relationships.addProviders(constructor);

        if (relationships.isEmpty()) {

            return standing;
        }
        final CodeBlock criteria;

        if (standing.isEmpty()) {

            criteria = CodeBlock.of(", $T.empty()", CRITERIA);
        } else {

            criteria = standing;
        }
        return CodeBlock.of("$L, $T.of($L, $L)", criteria, R2DBC_RELATIONSHIPS, relationships.registry(),
            relationships.relatedRows(RelationalRelationships.R2DBC_RELATED_ROWS));
    }
}
