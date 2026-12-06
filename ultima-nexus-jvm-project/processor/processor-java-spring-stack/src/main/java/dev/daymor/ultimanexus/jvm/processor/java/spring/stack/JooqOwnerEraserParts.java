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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * How a generated jOOQ owner eraser erases: one {@code DELETE} carrying the owner condition, preceded, when the
 * entity has attachments, by reading the ids of the owner's rows so their files can be removed first.
 *
 * <p>
 * An entity owned through a parent has no owner column to compare: its rows go with the parents the owner owns.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock body = JooqOwnerEraserParts.erasure(metadata, tables, "ACCOUNT", "OWNER", attachments);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnerEraserGenerator
 * @since  0.9.0
 */
final class JooqOwnerEraserParts {

    /** The jOOQ owned-row helper, which also deletes. */
    private static final ClassName JOOQ_ROWS
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.jooq", "JooqOwnedRows");

    /** The ownership scope a row-owner condition is built from. */
    private static final ClassName OWNERSHIP_SCOPE
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.security", "OwnershipScope");

    /** The jOOQ condition type. */
    private static final ClassName JOOQ_CONDITION = ClassName.get("org.jooq", "Condition");

    /** The DSL-context field of the jOOQ eraser. */
    private static final String DSL = "dsl";

    private JooqOwnerEraserParts() {

        // Not instantiable
    }

    /**
     * Returns the body of the eraser's {@code erase} method.
     *
     * @param  metadata    the entity metadata.
     * @param  tablesType  the code generator's {@code Tables} class.
     * @param  table       the entity's table constant on {@code tablesType}.
     * @param  ownerMember the owner column's member on the table.
     * @param  attachments the attachments whose files go with the rows.
     * @return             the statements, returning how many rows were erased.
     */
    static CodeBlock erasure(
        final EntityMetadata metadata, final ClassName tablesType, final String table, final String ownerMember,
        final OwnerEraserAttachments attachments) {

        if (attachments.isEmpty()) {

            return CodeBlock.builder()
                .addStatement(OwnerEraserAttachments.RETURN_VALUE, plain(metadata, tablesType, table, ownerMember))
                .build();
        }
        final CodeBlock owned = CodeBlock.of("$L$L", ownedBy(metadata, tablesType, table, ownerMember),
            inTenant(metadata, tablesType, table));

        return CodeBlock.builder()
            .addStatement("final $T owned = $L", JOOQ_CONDITION, owned)
            .add(attachments.erasing(metadata.boxedIdType(),
                CodeBlock.of("$T.ids($N, $T.$L, $T.$L.ID, owned)", JOOQ_ROWS, DSL, tablesType, table, tablesType,
                    table),
                CodeBlock.of("$T.erase($N, $T.$L, owned)", JOOQ_ROWS, DSL, tablesType, table)))
            .build();
    }

    private static CodeBlock plain(
        final EntityMetadata metadata, final ClassName tablesType, final String table, final String ownerMember) {

        if (metadata.ownership().derived() || metadata.tenantScope().emitsDiscriminatorColumn()) {

            return CodeBlock.of("$T.erase($N, $T.$L, $L$L)", JOOQ_ROWS, DSL, tablesType, table,
                ownedBy(metadata, tablesType, table, ownerMember), inTenant(metadata, tablesType, table));
        }
        return CodeBlock.of("$T.erase($N, $T.$L, $T.$L.$L, $N)", JOOQ_ROWS, DSL, tablesType, table, tablesType, table,
            ownerMember, OwnerEraserGenerator.OWNER_PARAM);
    }

    // An owner's rows of a tenant-scoped entity are erased within the request's tenant, as every other statement on
    // the table is confined: the same owner's rows of another tenant are that tenant's to erase.
    private static CodeBlock inTenant(final EntityMetadata metadata, final ClassName tablesType, final String table) {

        if (!metadata.tenantScope().emitsDiscriminatorColumn()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".and($T.of($N).condition($T.$L.TENANT_ID))", JooqClassNames.JOOQ_TENANCY,
            OwnerEraserGenerator.TENANT_CONTEXT_PARAM, tablesType, table);
    }

    private static CodeBlock ownedBy(
        final EntityMetadata metadata, final ClassName tablesType, final String table, final String ownerMember) {

        if (metadata.ownership().derived()) {

            return new JooqOwnershipEmitter(metadata, tablesType, table).ownedBy(OwnerEraserGenerator.OWNER_PARAM);
        }
        return CodeBlock.of("$T.scoped($T.$L.$L, $T.ownedOnly($N))", JOOQ_ROWS, tablesType, table, ownerMember,
            OWNERSHIP_SCOPE, OwnerEraserGenerator.OWNER_PARAM);
    }
}
