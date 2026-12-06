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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;

/**
 * Emits the tenant confinement of a generated jOOQ output adapter: the one place every generated statement on a
 * tenant-scoped table takes its tenant predicate from.
 *
 * <p>
 * The open-source jOOQ edition has no tenant filter (row-level policies are a commercial feature), so the adapter
 * of a row-level {@code @TenantScoped} entity receives the request's {@code TenantContext}, builds a
 * {@code JooqTenancy} from it, and every statement the emitters render asks this class for its predicate:
 * {@link #and()} joins {@code TENANT_ID = <the current tenant>} to a {@code WHERE}, {@link #insertSet()} writes it
 * into an inserted row, and {@link #confinedTo()} confines the query executor's pages, counts and aggregates. The
 * tenant is read when the statement is built, and a missing one fails closed. Every method renders nothing for an
 * entity that is not tenant-scoped, so an emitter calls them unconditionally.
 * </p>
 *
 * {@snippet :
 *
 * JooqTenantScope tenancy = new JooqTenantScope(metadata, tablesType, "NOTE");
 *
 * code.add(".where($T.NOTE.ID.eq(id)$L)", tablesType, tenancy.and());
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
final class JooqTenantScope {

    /** The adapter's tenancy field. */
    static final String TENANCY_FIELD = "tenancy";

    /** The constructor parameter receiving the request's tenant holder. */
    private static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** The field assignment of a constructor parameter. */
    private static final String ASSIGN = "this.$N = $N";

    /** The constructor parameter receiving the injected DSL context when the adapter guards it. */
    private static final String INJECTED_DSL_PARAM = "injectedDsl";

    /** The generated column constant of the tenant column. */
    private static final String TENANT_MEMBER = RelationalTenantColumn.COLUMN_NAME.toUpperCase(Locale.ROOT);

    /** The condition stating the current tenant of a table. */
    private static final String CONDITION_FORMAT = "this.$N.condition($T.$L.$L)";

    /** The generated {@code Tables} class. */
    private final ClassName tablesType;

    /** The entity's table constant. */
    private final String tableConstant;

    /** Whether the entity's own rows belong to a tenant. */
    private final boolean tableScoped;

    /** Whether the table's rows live in a schema of their own tenant. */
    private final boolean schemaRouted;

    /** Whether the entity references or links any tenant-scoped entity. */
    private final boolean reachesScopedTargets;

    /**
     * Creates the tenant confinement of one entity's adapter.
     *
     * @param metadata the entity metadata.
     * @param tables   the generated {@code Tables} class.
     * @param table    the entity's table constant.
     */
    JooqTenantScope(final EntityMetadata metadata, final ClassName tables, final String table) {

        this.tablesType = tables;
        this.tableConstant = table;
        this.tableScoped = metadata.tenantScope().emitsDiscriminatorColumn();
        this.schemaRouted = metadata.tenantScope().enabled() && !tableScoped;
        this.reachesScopedTargets = metadata.properties()
            .stream()
            .filter(PropertyDescriptor::isRelationship)
            .anyMatch(property -> property.relationship() != null
                && property.relationship().mappedBy().isEmpty()
                && property.relationship().targetAccess().tenantScoped());
    }

    /**
     * Whether the entity's own rows belong to a tenant.
     *
     * @return {@code true} when every statement on the table states the tenant.
     */
    boolean scoped() {

        return tableScoped;
    }

    /**
     * Whether the adapter reaches any tenant-scoped row, its own or a referenced one.
     *
     * @return {@code true} when the adapter holds a tenancy.
     */
    boolean applies() {

        return tableScoped || reachesScopedTargets;
    }

    /**
     * Whether the table's rows live in a schema of the tenant's own: no statement carries a tenant predicate, and
     * the context the adapter runs through refuses a connection while no tenant is bound.
     *
     * @return {@code true} under the schema strategy.
     */
    boolean schema() {

        return schemaRouted;
    }

    /**
     * Assigns the adapter's DSL context, guarded under the schema strategy so no statement runs with no tenant bound.
     *
     * <p>
     * Under the schema strategy the tenancy is created here, ahead of everything that reads the context, and
     * {@link #inject(TypeSpec.Builder, MethodSpec.Builder)} adds nothing more; under the row-level strategy the
     * context is assigned as it came.
     * </p>
     *
     * @param adapter     the adapter type being built.
     * @param constructor its constructor.
     * @param dslField    the name of the DSL context parameter and field.
     */
    void assignDsl(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor, final String dslField) {

        if (!schemaRouted) {

            constructor.addStatement(ASSIGN, dslField, dslField);
            return;
        }
        adapter.addField(
            FieldSpec.builder(JooqClassNames.JOOQ_TENANCY, TENANCY_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor
            .addParameter(ParameterSpec.builder(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $T.schema($N)", TENANCY_FIELD, JooqClassNames.JOOQ_TENANCY, TENANT_CONTEXT_PARAM)
            .addStatement("final $T $N = this.$N.confine($N)", JooqClassNames.DSL_CONTEXT, dslField, TENANCY_FIELD,
                INJECTED_DSL_PARAM)
            .addStatement(ASSIGN, dslField, dslField);
    }

    /**
     * The name of the constructor parameter receiving the injected DSL context.
     *
     * @param  dslField the name every initializer after the assignment reads the context under.
     * @return          the parameter name: the field's own unless the schema strategy guards the context, in which
     *                  case a local of the field's name hides the injected one so no initializer reads it unguarded.
     */
    String dslParameter(final String dslField) {

        if (schemaRouted) {

            return INJECTED_DSL_PARAM;
        }
        return dslField;
    }

    /**
     * Declares the tenancy the adapter's statements read the tenant through.
     *
     * @param adapter     the adapter type being built.
     * @param constructor its constructor.
     */
    void inject(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor) {

        if (schemaRouted || !applies()) {

            return;
        }
        adapter.addField(
            FieldSpec.builder(JooqClassNames.JOOQ_TENANCY, TENANCY_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor
            .addParameter(ParameterSpec.builder(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $T.of($N)", TENANCY_FIELD, JooqClassNames.JOOQ_TENANCY, TENANT_CONTEXT_PARAM);
    }

    /**
     * Returns the condition selecting the current tenant's rows of the entity's table.
     *
     * @return the condition, empty when the entity is not tenant-scoped.
     */
    CodeBlock condition() {

        if (!tableScoped) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(CONDITION_FORMAT, TENANCY_FIELD, tablesType, tableConstant, TENANT_MEMBER);
    }

    /**
     * Returns the conjunct a {@code WHERE} on the entity's table appends.
     *
     * @return {@code .and(<tenant condition>)}, empty when the entity is not tenant-scoped.
     */
    CodeBlock and() {

        if (!tableScoped) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".and($L)", condition());
    }

    /**
     * Returns the conjunct a {@code WHERE} on a related table appends when that table is tenant-scoped.
     *
     * @param  relatedTable  the related entity's table constant.
     * @param  relatedScoped whether the related entity is tenant-scoped.
     * @return               the conjunct, empty when the related entity is not tenant-scoped.
     */
    CodeBlock andRelated(final String relatedTable, final boolean relatedScoped) {

        if (!relatedScoped) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".and(" + CONDITION_FORMAT + ")", TENANCY_FIELD, tablesType, relatedTable, TENANT_MEMBER);
    }

    /**
     * Returns the assignment writing the current tenant into an inserted row.
     *
     * @return the {@code .set(TENANT_ID, …)} line, empty when the entity is not tenant-scoped.
     */
    CodeBlock insertSet() {

        if (!tableScoped) {

            return CodeBlock.of("");
        }
        return CodeBlock.of("    .set($T.$L.$L, this.$N.tenant())\n", tablesType, tableConstant, TENANT_MEMBER,
            TENANCY_FIELD);
    }

    /**
     * Returns the call confining the query executor to the current tenant's rows.
     *
     * @return {@code .confinedTo(this.tenancy, Tables.X.TENANT_ID)}, empty when the entity is not tenant-scoped.
     */
    CodeBlock confinedTo() {

        if (!tableScoped) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".confinedTo(this.$N, $T.$L.$L)", TENANCY_FIELD, tablesType, tableConstant, TENANT_MEMBER);
    }

    /**
     * Returns the condition selecting the current tenant's rows of a related table.
     *
     * @param  relatedTable the related entity's table constant.
     * @return              the condition.
     */
    CodeBlock relatedCondition(final String relatedTable) {

        return CodeBlock.of(CONDITION_FORMAT, TENANCY_FIELD, tablesType, relatedTable, TENANT_MEMBER);
    }
}
