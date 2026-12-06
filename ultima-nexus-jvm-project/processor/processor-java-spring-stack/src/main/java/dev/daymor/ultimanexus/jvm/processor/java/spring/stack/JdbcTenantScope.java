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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedReferenceTargets;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;

/**
 * Emits the tenant confinement of a generated Spring Data JDBC output adapter.
 *
 * <p>
 * The adapter of a row-level {@code @TenantScoped} entity, or of one referencing such an entity, receives the
 * request's {@code TenantContext} and builds a {@code JdbcTenancy} from it. Every statement then runs through it,
 * with no path left to opt out:
 * </p>
 * <ul>
 * <li>the adapter's aggregate-operations field holds the confined operations, never the injected template: the
 * constructor parameter is named apart from the field, so no initializer after the first can read the
 * unconfined one;</li>
 * <li>each runtime helper that renders its own SQL (aggregate executor, conditional writer, soft delete,
 * owned rows) is built {@code .confinedTo(tenancy)}, and refuses a tenant-scoped entity otherwise;</li>
 * <li>a write storing a reference to a tenant-scoped entity first checks, through the confined operations, that
 * the row it names is one of the caller's tenant, and answers another tenant's row as a missing one.</li>
 * </ul>
 *
 * {@snippet :
 *
 * JdbcTenantScope tenancy = new JdbcTenantScope(metadata);
 *
 * tenancy.inject(adapter, constructor);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class JdbcTenantScope {

    /** The adapter's tenancy field. */
    static final String TENANCY_FIELD = "tenancy";

    /** The constructor parameter receiving the request's tenant holder. */
    private static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** The constructor parameter receiving the injected template when the adapter confines it. */
    private static final String INJECTED_TEMPLATE_PARAM = "aggregateTemplate";

    /** The constructor parameter receiving the injected SQL operations when the adapter guards them. */
    private static final String INJECTED_SQL_PARAM = "namedJdbcOperations";

    /** The bean accessor reading a reference off the stored entity. */
    private static final String GETTER_PREFIX = "get";

    /** Whether the entity's own rows belong to a tenant, told apart by a discriminator column. */
    private final boolean scoped;

    /** Whether the entity's own rows live in a schema of their own tenant. */
    private final boolean schemaRouted;

    /** The to-one references to tenant-scoped entities. */
    private final List<PropertyDescriptor> references;

    /** Whether the entity stores a many-to-many collection of tenant-scoped rows, whose members it checks. */
    private final boolean collectionMembers;

    /**
     * Creates the tenant confinement of one entity's adapter.
     *
     * @param metadata the entity metadata.
     */
    JdbcTenantScope(final EntityMetadata metadata) {

        this.scoped = metadata.tenantScope().emitsDiscriminatorColumn();
        this.schemaRouted = metadata.tenantScope().enabled() && !scoped;
        this.references = metadata.tenantScopedTargetReferences();
        this.collectionMembers = new JdbcCollectionLinks(metadata, metadata.entityTypeName()).reachesTenantScopedRows();
    }

    /**
     * Whether the adapter reaches any tenant-scoped row, its own or a referenced one.
     *
     * @return {@code true} when the adapter confines its statements.
     */
    boolean applies() {

        return scoped || schemaRouted || !references.isEmpty() || collectionMembers;
    }

    /**
     * Whether the entity's tenant lives in a schema of its own: no statement carries a tenant predicate, and every
     * one is refused when no tenant is bound.
     *
     * @return {@code true} under the schema strategy.
     */
    boolean schema() {

        return schemaRouted;
    }

    /**
     * The name of the constructor parameter receiving the injected SQL operations.
     *
     * @param  sqlField the name the adapter's initializers read the operations under.
     * @return          the parameter name: the field's own unless the schema strategy guards the operations.
     */
    String sqlParameter(final String sqlField) {

        if (schemaRouted) {

            return INJECTED_SQL_PARAM;
        }
        return sqlField;
    }

    /**
     * The name of the constructor parameter receiving the injected template.
     *
     * @param  templateField the adapter's template field.
     * @return               the parameter name: the field's own when nothing is confined.
     */
    String templateParameter(final String templateField) {

        if (applies()) {

            return INJECTED_TEMPLATE_PARAM;
        }
        return templateField;
    }

    /**
     * Declares the tenancy and assigns the template field, confined when the adapter reaches tenant-scoped rows.
     *
     * <p>
     * Must be the constructor's first assignment of the template: every initializer after it reads the field.
     * </p>
     *
     * @param adapter       the adapter type being built.
     * @param constructor   its constructor.
     * @param templateField the adapter's template field.
     */
    void assignTemplate(
        final TypeSpec.Builder adapter, final MethodSpec.Builder constructor, final String templateField) {

        if (!applies()) {

            constructor.addStatement("this.$N = $N", templateField, templateField);
            return;
        }
        adapter.addField(
            FieldSpec.builder(JdbcStackClassNames.JDBC_TENANCY, TENANCY_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        constructor
            .addParameter(ParameterSpec.builder(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $T.$L($N)", TENANCY_FIELD, JdbcStackClassNames.JDBC_TENANCY, factory(),
                TENANT_CONTEXT_PARAM)
            .addStatement("this.$N = this.$N.confine($N)", templateField, TENANCY_FIELD, INJECTED_TEMPLATE_PARAM);
    }

    /**
     * Declares the SQL operations every runtime helper renders its statements through, guarded under the schema
     * strategy so a helper cannot run a statement with no tenant bound.
     *
     * <p>
     * A local of the field's own name hides the renamed parameter, so every initializer after it reads the guarded
     * operations. Under the row-level strategy nothing is emitted: the helpers state the tenant predicate.
     * </p>
     *
     * @param constructor the adapter's constructor.
     * @param sqlField    the name the initializers read the operations under.
     */
    void guardSql(final MethodSpec.Builder constructor, final String sqlField) {

        if (schemaRouted) {

            constructor.addStatement("final $T $N = this.$N.confine($N)", JdbcStackClassNames.NAMED_JDBC_OPERATIONS,
                sqlField, TENANCY_FIELD, INJECTED_SQL_PARAM);
        }
    }

    private String factory() {

        if (schemaRouted) {

            return "schema";
        }
        return "of";
    }

    /**
     * Returns the call confining a runtime helper to the current tenant, appended to its construction.
     *
     * @return {@code .confinedTo(this.tenancy)}, or nothing when the adapter confines nothing.
     */
    CodeBlock confinedTo() {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(".confinedTo(this.$N)", TENANCY_FIELD);
    }

    /**
     * Returns the checks a write runs before storing references to tenant-scoped entities.
     *
     * <p>
     * The lookup goes through the confined template, so a row of another tenant is answered exactly as an absent
     * one, before anything is stored.
     * </p>
     *
     * @param  templateField the adapter's template field.
     * @param  entityLocal   the local holding the entity about to be written.
     * @return               the checks, empty when the entity references no tenant-scoped entity.
     */
    CodeBlock referenceChecks(final String templateField, final String entityLocal) {

        final CodeBlock.Builder code = CodeBlock.builder();

        for (final PropertyDescriptor reference: references) {

            final String accessor = GETTER_PREFIX
                + Character.toUpperCase(reference.fieldName().charAt(0))
                + reference.fieldName().substring(1);
            code.beginControlFlow("if ($N.$N() != null && !$N.existsById($N.$N().getId(), $T.class))", entityLocal,
                accessor, templateField, entityLocal, accessor, reference.relationship().targetEntityType())
                .addStatement("throw new $T($S, $N.$N().getId())", OwnedRowClassNames.NOT_FOUND_EXCEPTION,
                    OwnedReferenceTargets.sourceNameOf(reference), entityLocal, accessor)
                .endControlFlow();
        }
        return code.build();
    }
}
