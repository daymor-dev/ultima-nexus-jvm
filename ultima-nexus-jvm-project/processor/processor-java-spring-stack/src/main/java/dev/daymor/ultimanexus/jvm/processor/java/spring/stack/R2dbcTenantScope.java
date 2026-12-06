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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Emits the tenant confinement of a generated R2DBC output adapter.
 *
 * <p>
 * The adapter of a {@code @TenantScoped} entity, or of one referencing such an entity, receives the request's
 * {@code TenantContext} and confines its template through {@code R2dbcTenancy} once, in its constructor: the field
 * every statement and every runtime helper runs through holds the confined operations, never the injected template,
 * whose constructor parameter is named apart so no initializer after the first can read the unconfined one. The
 * tenant itself is read from the subscribing pipeline's context when each statement is subscribed, so nothing the
 * adapter assembles can capture it too early.
 * </p>
 *
 * <p>
 * Under the row-level strategy every statement states the tenant column; under the schema strategy the connection
 * already selects the tenant's schema, so the confined operations only refuse a statement run with no tenant, instead
 * of reading the default schema.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcTenantScope tenancy = new R2dbcTenantScope(metadata);
 *
 * tenancy.assignTemplate(constructor, "template");
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class R2dbcTenantScope {

    /** The constructor parameter receiving the request's tenant holder. */
    static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** The constructor parameter receiving the injected template when the adapter confines it. */
    private static final String INJECTED_TEMPLATE_PARAM = "entityTemplate";

    /** The entity the adapter stores. */
    private final ClassName entityType;

    /** Whether the entity's rows are told apart by a tenant column. */
    private final boolean rowLevel;

    /** Whether the entity's rows live in the tenant's own schema. */
    private final boolean schema;

    /** Whether a reference points at a tenant-scoped entity. */
    private final boolean references;

    /**
     * Creates the tenant confinement of one entity's adapter.
     *
     * @param metadata the entity metadata.
     */
    R2dbcTenantScope(final EntityMetadata metadata) {

        this.entityType = metadata.entityTypeName();
        this.rowLevel = metadata.tenantScope().emitsDiscriminatorColumn();
        this.schema = metadata.tenantScope().enabled() && !rowLevel;
        this.references = !metadata.tenantScopedTargetReferences().isEmpty();
    }

    /**
     * Whether the adapter reaches any tenant-scoped row, its own or a referenced one.
     *
     * @return {@code true} when the adapter confines its statements.
     */
    boolean applies() {

        return rowLevel || schema || references;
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
     * Assigns the template field, confined when the adapter reaches tenant-scoped rows.
     *
     * <p>
     * Must be the constructor's first assignment of the template: every initializer after it reads the field.
     * </p>
     *
     * @param constructor   the adapter's constructor.
     * @param templateField the adapter's template field.
     */
    void assignTemplate(final MethodSpec.Builder constructor, final String templateField) {

        if (!applies()) {

            constructor.addStatement("this.$N = $N", templateField, templateField);
            return;
        }
        constructor.addParameter(ParameterSpec.builder(R2dbcClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
            .addModifiers(Modifier.FINAL)
            .build()).addStatement("this.$N = $L.confine($N)", templateField, tenancy(), INJECTED_TEMPLATE_PARAM);
    }

    /**
     * Adds the tenant-holder parameter a confining constructor takes.
     *
     * @param constructor the constructor under construction.
     */
    void addContextParameter(final MethodSpec.Builder constructor) {

        if (applies()) {

            constructor.addParameter(ParameterSpec.builder(R2dbcClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
                .addModifiers(Modifier.FINAL)
                .build());
        }
    }

    /**
     * Returns the expression confining a template to the request's tenant.
     *
     * <p>
     * For the collaborators of the adapter that take a template of their own, such as a projection reader or an
     * eraser: they are handed the confined operations, so none of their statements can leave the tenant.
     * </p>
     *
     * @param  template the expression naming the unconfined template.
     * @return          the expression, the template itself when nothing is confined.
     */
    CodeBlock confined(final String template) {

        if (!applies()) {

            return CodeBlock.of("$N", template);
        }
        return CodeBlock.of("$L.confine($N)", tenancy(), template);
    }

    private CodeBlock tenancy() {

        if (schema) {

            return CodeBlock.of("$T.schema($N, $T.class)", R2dbcClassNames.R2DBC_TENANCY, TENANT_CONTEXT_PARAM,
                entityType);
        }
        return CodeBlock.of("$T.rowLevel($N)", R2dbcClassNames.R2DBC_TENANCY, TENANT_CONTEXT_PARAM);
    }
}
