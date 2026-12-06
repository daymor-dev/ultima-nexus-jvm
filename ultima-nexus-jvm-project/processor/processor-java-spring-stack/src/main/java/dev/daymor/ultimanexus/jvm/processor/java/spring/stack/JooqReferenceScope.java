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

import java.util.Locale;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedReferenceTargets;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the check a generated jOOQ adapter runs before it stores a to-one
 * reference to an owned entity.
 *
 * <p>
 * The reference is stored by identifier alone, so the row it names is looked up
 * inside the caller's read scope of the referenced entity, as a condition on that
 * entity's own table; one the caller may not read is refused as a missing row. The
 * check runs before the write, so nothing is stored for a refused request.
 * </p>
 *
 * {@snippet :
 *
 * JooqReferenceScope references = new JooqReferenceScope(metadata, tablesType);
 *
 * code.add(references.check(reference, "model.getPlaylist()", "getId"));
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedReferenceTargets
 * @since  0.9.0
 */
final class JooqReferenceScope {

    /** The adapter's context field. */
    private static final String DSL_FIELD = "dsl";

    /** The thread-bound transition mode, during which references are not re-checked. */
    private static final ClassName TRANSITION_SCOPES
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.security", "TransitionScopes");

    /** The id member every generated table carries. */
    private static final String ID_MEMBER = "ID";

    /** The statement refusing a reference as a missing row. */
    private static final String THROW_NOT_FOUND = "throw new $T($S, $L.$N())";

    /** The references to owned entities. */
    private final OwnedReferenceTargets targets;

    /** The table of the entity being written, which the target's grants are matched against. */
    private final String entityTable;

    /** The tenant confinement of references to tenant-scoped entities. */
    private final JooqTenantScope tenancy;

    /** The generated {@code Tables} class. */
    private final ClassName tablesType;

    JooqReferenceScope(final EntityMetadata metadata, final ClassName tables, final JooqTenantScope tenantScope) {

        this.tenancy = tenantScope;

        this.entityTable = NamingConventions.toSnakeCase(metadata.entitySimpleName());
        this.targets = OwnedReferenceTargets.of(metadata);
        this.tablesType = tables;
    }

    boolean covers(final PropertyDescriptor reference) {

        return targets.references().contains(reference);
    }

    void inject(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor) {

        targets.inject(adapter, constructor, "this.$N = $N");
    }

    CodeBlock check(final PropertyDescriptor reference, final String related, final String idAccessor) {

        final TargetAccess target = reference.relationship().targetAccess();
        final String table = NamingConventions.toSnakeCase(target.entityName()).toUpperCase(Locale.ROOT);
        final String ownership = OwnedReferenceTargets.fieldOf(reference);

        return CodeBlock.builder()
            .beginControlFlow("if (!$T.active() && $L != null && !$T.rowInScope($N, $T.$L, $T.$L.$L, $L.$N(), $L))",
                TRANSITION_SCOPES, related, JooqClassNames.JOOQ_OWNED_ROWS, DSL_FIELD, tablesType, table, tablesType,
                table, ID_MEMBER, related, idAccessor, inReadScope(table, target, ownership, reference))
            .addStatement(THROW_NOT_FOUND, OwnedRowClassNames.NOT_FOUND_EXCEPTION, target.entityName(), related,
                idAccessor)
            .endControlFlow()
            .build();
    }

    /**
     * Whether a write storing this reference must find the row it names in the caller's tenant.
     *
     * @param  reference a relationship property of the entity.
     * @return           {@code true} when the related entity is tenant-scoped.
     */
    boolean tenantScoped(final PropertyDescriptor reference) {

        return reference.relationship() != null && reference.relationship().targetAccess().tenantScoped();
    }

    /**
     * Returns the check refusing a reference to a row of another tenant, as a missing row.
     *
     * @param  reference  the relationship property.
     * @param  related    the expression of the related model the write names.
     * @param  idAccessor the accessor reading the related model's id.
     * @return            the check.
     */
    CodeBlock tenantCheck(final PropertyDescriptor reference, final String related, final String idAccessor) {

        final String table = NamingConventions.toSnakeCase(reference.relationship().targetSourceType().simpleName())
            .toUpperCase(Locale.ROOT);

        return CodeBlock.builder()
            .beginControlFlow("if ($L != null && !$N.fetchExists($T.$L, $T.$L.$L.eq($L.$N()).and($L)))", related,
                DSL_FIELD, tablesType, table, tablesType, table, ID_MEMBER, related, idAccessor,
                tenancy.relatedCondition(table))
            .addStatement(THROW_NOT_FOUND, OwnedRowClassNames.NOT_FOUND_EXCEPTION,
                reference.relationship().targetSourceType().simpleName(), related, idAccessor)
            .endControlFlow()
            .build();
    }

    /**
     * Returns the check refusing a member of a collection the write names but the caller cannot reach: a row that does
     * not exist, or, for a tenant-scoped entity, one of another tenant. It is a client error of the body, as on every
     * other store, not a missing path.
     *
     * @param  reference  the collection's relationship property.
     * @param  related    the expression of the related model the write names.
     * @param  idAccessor the accessor reading the related model's id.
     * @return            the check.
     */
    CodeBlock memberCheck(final PropertyDescriptor reference, final String related, final String idAccessor) {

        final String name = reference.relationship().targetSourceType().simpleName();
        final String table = NamingConventions.toSnakeCase(name).toUpperCase(Locale.ROOT);
        final CodeBlock exists
            = CodeBlock.of("$T.$L.$L.eq($L.$N())", tablesType, table, ID_MEMBER, related, idAccessor);
        final CodeBlock condition;

        if (tenantScoped(reference)) {

            condition = CodeBlock.of("$L.and($L)", exists, tenancy.relatedCondition(table));
        } else {

            condition = exists;
        }
        return CodeBlock.builder()
            .beginControlFlow("if (!$N.fetchExists($T.$L, $L))", DSL_FIELD, tablesType, table, condition)
            .addStatement("throw new $T($S + $L.$N() + $S)", SpringClassNames.INVALID_INPUT_EXCEPTION, name + " ",
                related, idAccessor, " does not exist")
            .endControlFlow()
            .build();
    }

    // A row that is itself a grant names the row it opens, and that reference is checked against the owner's
    // writable scope, never the read scope: a grantee or a reader of a published row cannot hand the row on.
    private CodeBlock inReadScope(
        final String table, final TargetAccess target, final String ownership, final PropertyDescriptor reference) {

        final CodeBlock scope = CodeBlock.of("($N.policy().grantedBy($S, $S) ? $N.writableScope() : $N.readScope())",
            ownership, entityTable, reference.fieldName().toLowerCase(Locale.ROOT) + "_id", ownership, ownership);

        if (target.publishedColumn().isEmpty()) {

            return CodeBlock.of("$T.scoped($T.$L.$L, $L)", JooqClassNames.JOOQ_OWNED_ROWS, tablesType, table,
                member(target.ownerColumn()), scope);
        }
        return CodeBlock.of("$T.scoped($T.$L.$L, $T.$L.$L, $L)", JooqClassNames.JOOQ_OWNED_ROWS, tablesType, table,
            member(target.ownerColumn()), tablesType, table, member(target.publishedColumn()), scope);
    }

    // The target access carries the column as the schema declares it, quoted when it is a reserved word.
    private static String member(final String column) {

        return column.replace("\"", "").toUpperCase(Locale.ROOT);
    }
}
