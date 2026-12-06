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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkStackContext;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;

/**
 * Emits the tenant confinement of a generated jOOQ many-to-many link port.
 *
 * <p>
 * The join table holds no tenant of its own: a pair belongs to the tenant of the rows it joins. When either side is
 * tenant-scoped, the port checks the side's row is one of the caller's tenant before it writes, deletes or probes a
 * pair, reads only the pairs whose owner is the caller's tenant's, and confines the related page to the caller's
 * tenant's targets; another tenant's row is answered as an absent one.
 * </p>
 *
 * {@snippet :
 *
 * JooqLinkTenancy tenancy = new JooqLinkTenancy(context, tables);
 *
 * tenancy.inject(builder, constructor);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqLinkOutputPortEmitter
 * @since  0.9.0
 */
final class JooqLinkTenancy {

    /** The port's tenancy field. */
    static final String TENANCY_FIELD = "tenancy";

    /** The method answering whether both rows of a pair are the caller's tenant's. */
    static final String HELD_METHOD = "held";

    /** The test of a pair whose rows are not both the caller's tenant's. */
    private static final String UNHELD = "if (!$N($L, $L))";

    /** The constructor parameter receiving the request's tenant holder. */
    private static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** The owner-id parameter of the held check. */
    private static final String OWNER_ID = "ownerId";

    /** The target-id parameter of the held check. */
    private static final String TARGET_ID = "targetId";

    /** The adapter's jOOQ DSL field. */
    private static final String DSL_FIELD = "dsl";

    /** The generated column constant of every table's id. */
    private static final String ID_MEMBER = "ID";

    /** The generated column constant of the tenant column. */
    private static final String TENANT_MEMBER = RelationalTenantColumn.COLUMN_NAME.toUpperCase(Locale.ROOT);

    /** The condition stating the current tenant of a table. */
    private static final String CONDITION = "this.$N.condition($T.$L.$L)";

    /** The generated {@code Tables} class. */
    private final ClassName tables;

    /** The owning entity's table constant. */
    private final String ownerTable;

    /** The related entity's table constant. */
    private final String targetTable;

    /** Whether the owning side's rows belong to a tenant. */
    private final boolean ownerTenantScoped;

    /** Whether the related side's rows belong to a tenant. */
    private final boolean targetTenantScoped;

    /** Whether the owning side's rows live in a schema of their own tenant. */
    private final boolean ownerSchema;

    /**
     * Creates the confinement of one link surface.
     *
     * @param context    the link surface being generated.
     * @param tablesType the generated {@code Tables} class.
     */
    JooqLinkTenancy(final LinkStackContext context, final ClassName tablesType) {

        this.tables = tablesType;
        this.ownerTable = NamingConventions.toSnakeCase(context.metadata().entitySimpleName()).toUpperCase(Locale.ROOT);
        this.targetTable = NamingConventions.toSnakeCase(context.relationship().targetSourceType().simpleName())
            .toUpperCase(Locale.ROOT);
        this.ownerTenantScoped = context.metadata().tenantScope().emitsDiscriminatorColumn();
        this.targetTenantScoped = context.relationship().targetAccess().tenantScoped();
        this.ownerSchema = context.metadata().tenantScope().enabled() && !ownerTenantScoped;
    }

    /**
     * Whether the owning side's rows live in a schema of the tenant's own: the port's statements run on the tenant's
     * routed connection and state no predicate, but each is refused when no tenant is bound.
     *
     * @return {@code true} under the schema strategy.
     */
    boolean schema() {

        return ownerSchema;
    }

    /**
     * Whether either side's rows belong to a tenant.
     *
     * @return {@code true} when the port confines its statements.
     */
    boolean applies() {

        return ownerTenantScoped || targetTenantScoped;
    }

    /**
     * Declares the tenancy the port's statements read the tenant through.
     *
     * @param port        the port type being built.
     * @param constructor its constructor.
     */
    void inject(final TypeSpec.Builder port, final MethodSpec.Builder constructor) {

        if (!applies()) {

            return;
        }
        port.addField(
            FieldSpec.builder(JooqClassNames.JOOQ_TENANCY, TENANCY_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor
            .addParameter(ParameterSpec.builder(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $T.of($N)", TENANCY_FIELD, JooqClassNames.JOOQ_TENANCY, TENANT_CONTEXT_PARAM);
    }

    /**
     * Returns the call confining the related page to the caller's tenant's targets.
     *
     * @return the call, empty when the target is not tenant-scoped.
     */
    CodeBlock confinedTo() {

        if (!targetTenantScoped) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".confinedTo(this.$N, $T.$L.$L)", TENANCY_FIELD, tables, targetTable, TENANT_MEMBER);
    }

    /**
     * Returns the conjunct narrowing join-table rows to those whose owner is the caller's tenant's.
     *
     * @param  ownerColumn the join table's owner-id column constant.
     * @param  joinTable   the join table's constant.
     * @return             the conjunct, empty when the owner is not tenant-scoped.
     */
    CodeBlock ownerHeld(final String joinTable, final String ownerColumn) {

        if (!ownerTenantScoped) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".and($T.$L.$L.in($N.select($T.$L.$L).from($T.$L).where(" + CONDITION + ")))", tables,
            joinTable, ownerColumn, DSL_FIELD, tables, ownerTable, ID_MEMBER, tables, ownerTable, TENANCY_FIELD, tables,
            ownerTable, TENANT_MEMBER);
    }

    /**
     * The method answering whether the rows a pair joins are the caller's tenant's.
     *
     * @return the method.
     */
    MethodSpec heldMethod() {

        final CodeBlock.Builder held = CodeBlock.builder();

        if (ownerTenantScoped) {

            held.add(rowHeld(ownerTable, OWNER_ID));
        }

        if (ownerTenantScoped && targetTenantScoped) {

            held.add(" && ");
        }

        if (targetTenantScoped) {

            held.add(rowHeld(targetTable, TARGET_ID));
        }
        return MethodSpec.methodBuilder(HELD_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(Object.class, OWNER_ID).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, TARGET_ID).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L", held.build())
            .build();
    }

    /**
     * Returns the guard refusing a pair whose rows are not both the caller's tenant's, as a missing row.
     *
     * @param  ownerId   the owner-id expression.
     * @param  targetId  the target-id expression.
     * @param  ownerName the owning entity's name the refusal reports.
     * @param  key       the expression of the pair's key the refusal reports.
     * @return           the guard, empty when neither side is tenant-scoped.
     */
    CodeBlock
        refuseUnheld(final CodeBlock ownerId, final CodeBlock targetId, final String ownerName, final String key) {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder()
            .beginControlFlow(UNHELD, HELD_METHOD, ownerId, targetId)
            .addStatement("throw new $T($S, $N)", OwnedRowClassNames.NOT_FOUND_EXCEPTION, ownerName, key)
            .endControlFlow()
            .build();
    }

    /**
     * Returns the prefix answering absent for a pair whose rows are not both the caller's tenant's.
     *
     * @param  ownerId  the owner-id expression.
     * @param  targetId the target-id expression.
     * @return          {@code held(…) && }, empty when neither side is tenant-scoped.
     */
    CodeBlock heldPrefix(final CodeBlock ownerId, final CodeBlock targetId) {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of("$N($L, $L) && ", HELD_METHOD, ownerId, targetId);
    }

    /**
     * Returns the guard skipping a removal of a pair whose rows are not both the caller's tenant's.
     *
     * @param  ownerId  the owner-id expression.
     * @param  targetId the target-id expression.
     * @return          the guard, empty when neither side is tenant-scoped.
     */
    CodeBlock skipUnheld(final CodeBlock ownerId, final CodeBlock targetId) {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder()
            .beginControlFlow(UNHELD, HELD_METHOD, ownerId, targetId)
            .addStatement("return")
            .endControlFlow()
            .build();
    }

    private CodeBlock rowHeld(final String table, final String id) {

        return CodeBlock.of(
            "$N.fetchExists($T.$L, $T.$L.$L.eq($T.$L.$L.getDataType().convert($N)).and(" + CONDITION + "))", DSL_FIELD,
            tables, table, tables, table, ID_MEMBER, tables, table, ID_MEMBER, id, TENANCY_FIELD, tables, table,
            TENANT_MEMBER);
    }
}
