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

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the soft delete of a generated jOOQ adapter: the delete that hides a row instead of removing it, the restore,
 * the trash listing, and the visibility restriction every read and write carries.
 *
 * <p>
 * jOOQ has no soft delete, so the table carries a {@code deleted} flag column (the migration creates it, and the
 * generated {@code Tables} class exposes it) and every statement names the flag through the typed column. A delete or
 * restore is one {@code UPDATE} whose {@code WHERE} clause carries the flag's expected value, so a delete that matches
 * no visible row changes nothing and nothing can change the row between a check and the write. Every other statement
 * the adapter issues — the by-id lookups, the replacement, the conditional writes — conjoins {@code deleted = false},
 * and the query executor is constructed with it as its standing condition, so no page, count or aggregate can return
 * a row the restriction hides.
 * </p>
 *
 * {@snippet :
 *
 * JooqSoftDeleteEmitter softDelete = new JooqSoftDeleteEmitter(metadata, tablesType, "ACCOUNT");
 *
 * CodeBlock visible = softDelete.visible();
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
final class JooqSoftDeleteEmitter {

    /** The {@code DSLContext} field name. */
    private static final String DSL_FIELD = "dsl";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The id parameter the by-id operations bind. */
    private static final String ID_PARAM = "id";

    /** The flag column member every soft-deleting generated table carries. */
    private static final String DELETED_MEMBER = "DELETED";

    /** The id column member every generated table carries. */
    private static final String ID_MEMBER = "ID";

    /** The entity whose adapter is being generated. */
    private final EntityMetadata metadata;

    /** The generated {@code Tables} class. */
    private final ClassName tablesType;

    /** The entity's table constant on {@link #tablesType}. */
    private final String tableConstant;

    /** The tenant confinement of the entity's table. */
    private final JooqTenantScope tenancy;

    /**
     * Creates an emitter for the entity's soft delete.
     *
     * @param entityMetadata the entity metadata.
     * @param tables         the generated {@code Tables} class.
     * @param table          the entity's table constant on it.
     * @param tenantScope    the tenant confinement of the entity's table.
     */
    JooqSoftDeleteEmitter(
        final EntityMetadata entityMetadata, final ClassName tables, final String table,
        final JooqTenantScope tenantScope) {

        this.metadata = entityMetadata;
        this.tenancy = tenantScope;
        this.tablesType = tables;
        this.tableConstant = table;
    }

    /**
     * Whether the entity soft-deletes at all.
     *
     * @return {@code true} when a delete hides the row instead of removing it.
     */
    boolean applies() {

        // An owned entity is refused before generation (FlagSoftDeletePrecondition), because the scope-taking ports
        // have no restore or trash peer. The diagnostic fails the compilation, so what is emitted for it is moot;
        // emitting no soft delete rather than throwing keeps the author looking at that diagnostic instead of at a
        // processor stack trace.
        return metadata.softDelete() && !metadata.owned();
    }

    /**
     * Whether the adapter also restores rows and lists the trash.
     *
     * @param  ops the entity's operation set.
     * @return     {@code true} when the entity is restorable and can be deleted.
     */
    boolean restorable(final CrudOperationSet ops) {

        return SoftDeletePortSurface.restorable(metadata, ops);
    }

    /**
     * The condition a visible row satisfies.
     *
     * @return the expression of {@code deleted = false} on the entity's table.
     */
    CodeBlock visible() {

        return CodeBlock.of("$T.$L.$L.$L()", tablesType, tableConstant, DELETED_MEMBER, state(false));
    }

    /**
     * The argument an executor is constructed with after the entity class: the standing condition that confines it to
     * the visible rows, or nothing.
     *
     * @return the leading comma and condition expression, or an empty block.
     */
    CodeBlock standing() {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(", $L", visible());
    }

    /**
     * The line of an insert that writes the flag {@code false}: the column is {@code NOT NULL} and has no default,
     * and only the soft-delete statements may ever set it to anything else.
     *
     * @return the chained {@code set} line, or an empty block when the entity does not soft-delete.
     */
    CodeBlock insertFlag() {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of("    .set($T.$L.$L, false)\n", tablesType, tableConstant, DELETED_MEMBER);
    }

    /**
     * The ports the adapter fulfils on top of the delete, when the entity is restorable.
     *
     * @param  ops        the entity's operation set.
     * @param  domainType the domain type the ports speak.
     * @param  idType     the entity's id type.
     * @return            the restore and trash ports, empty when the entity is not restorable.
     */
    List<TypeName> ports(final CrudOperationSet ops, final ClassName domainType, final TypeName idType) {

        return SoftDeletePortSurface.ports(metadata, ops, domainType, idType);
    }

    /**
     * The abstract methods the composed port interface declares beyond the framework ports it extends.
     *
     * @param  ops the entity's operation set.
     * @return     the snapshot loader the restore evaluates its precondition through, empty when the entity is not
     *             restorable.
     */
    List<MethodSpec> interfaceMethods(final CrudOperationSet ops) {

        return SoftDeletePortSurface.interfaceMethods(metadata, ops);
    }

    /**
     * The statement of {@code deleteById}: hides the visible row, doing nothing when no visible row has the id.
     *
     * @return the statement.
     */
    CodeBlock deleteBody() {

        return flagUpdate(true, false);
    }

    /**
     * The {@code restoreById} implementation: shows the soft-deleted row again, doing nothing when no soft-deleted row
     * has the id.
     *
     * @param  idType the entity's id type.
     * @return        the method specification.
     */
    MethodSpec restoreMethod(final TypeName idType) {

        return SoftDeletePortSurface.restoreMethod(idType).addCode(flagUpdate(false, true)).build();
    }

    /**
     * The {@code findAllDeleted} implementation: the trash in identifier order, hydrated and mapped the way a visible
     * row is.
     *
     * @param  entityType the stored entity type.
     * @param  domainType the domain type the port speaks.
     * @param  hydrated   whether a fetched row is hydrated with its relationships before it is returned.
     * @return            the method specification.
     */
    MethodSpec findAllDeletedMethod(final ClassName entityType, final ClassName domainType, final boolean hydrated) {

        final CodeBlock.Builder rows = CodeBlock.builder()
            .add("$N.selectFrom($T.$L).where($T.$L.$L.$L()$L).orderBy($T.$L.$L).fetchInto($T.class).stream()",
                DSL_FIELD, tablesType, tableConstant, tablesType, tableConstant, DELETED_MEMBER, state(true),
                tenancy.and(), tablesType, tableConstant, ID_MEMBER, entityType);

        if (hydrated) {

            rows.add(".map(this::$L)", JooqHydrationEmitter.HYDRATE_METHOD);
        }

        if (!entityType.equals(domainType)) {

            rows.add(".map($N::toDomain)", MAPPER_FIELD);
        }
        return SoftDeletePortSurface.findAllDeletedMethod(domainType)
            .addStatement("return $L.toList()", rows.build())
            .build();
    }

    /**
     * The {@code loadVersionSnapshotIncludingDeleted} implementation: the freshness coordinates of a soft-deleted
     * row, empty for a row that is live or absent, which is what makes restoring one {@code 404}.
     *
     * @param  entityType the stored entity type.
     * @param  idType     the entity's id type.
     * @return            the method specification.
     */
    MethodSpec snapshotMethod(final ClassName entityType, final TypeName idType) {

        return SoftDeletePortSurface.snapshotMethod(idType)
            .addStatement(
                "return $N.selectFrom($T.$L).where($L.and($T.$L.$L.$L())).fetchOptionalInto($T.class)"
                    + ".map(entity -> "
                    + EntitySnapshot.expression(metadata, "entity")
                    + ")",
                DSL_FIELD, tablesType, tableConstant, idMatch(), tablesType, tableConstant, DELETED_MEMBER, state(true),
                entityType, SpringClassNames.VERSION_SNAPSHOT)
            .build();
    }

    // One UPDATE moves the row between the two states and names the state it expects, so a row that is not in it
    // — absent, or already moved by another request — is matched by nothing and left as it is.
    private CodeBlock flagUpdate(final boolean target, final boolean expected) {

        return CodeBlock.builder()
            .addStatement("$N.update($T.$L).set($T.$L.$L, $L).where($L.and($T.$L.$L.$L())).execute()", DSL_FIELD,
                tablesType, tableConstant, tablesType, tableConstant, DELETED_MEMBER, target, idMatch(), tablesType,
                tableConstant, DELETED_MEMBER, state(expected))
            .build();
    }

    private static String state(final boolean deleted) {

        if (deleted) {

            return "isTrue";
        }
        return "isFalse";
    }

    private CodeBlock idMatch() {

        return CodeBlock.of("$T.$L.$L.eq($N)$L", tablesType, tableConstant, ID_MEMBER, ID_PARAM, tenancy.and());
    }
}
