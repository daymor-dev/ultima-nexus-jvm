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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;

/**
 * Builds the Hibernate row-level tenant-discriminator field
 * ({@code @TenantId tenantId}) contributed to a tenant-scoped entity.
 *
 * <p>
 * Hibernate populates the {@code @TenantId} field automatically when an
 * entity is made persistent and filters reads by the current tenant, so
 * the generated field is nullable (unset before persist) and carries a
 * plain read accessor plus a Lombok builder property. Schema-per-tenant
 * entities need no such column — the caller gates on the strategy
 * before invoking this factory.
 * </p>
 *
 * {@snippet :
 *
 * SpecialFieldsContribution tenant = TenantIdFieldFactory.contribution();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TenantIdFieldFactory {

    /** The Hibernate annotations package. */
    private static final String HIBERNATE_ANNOTATIONS = "org.hibernate.annotations";

    /** Hibernate's {@code @TenantId} annotation. */
    private static final ClassName TENANT_ID = ClassName.get(HIBERNATE_ANNOTATIONS, "TenantId");

    /** Field name for the row-level tenant discriminator. */
    private static final String TENANT_ID_FIELD = RelationalTenantColumn.PROPERTY;

    /** Accessor name for the tenant discriminator. */
    private static final String TENANT_ID_GETTER = "getTenantId";

    private TenantIdFieldFactory() {

        // Not instantiable
    }

    /**
     * Returns the special-field contribution for the row-level tenant
     * discriminator.
     *
     * @return the {@code @TenantId} field, getter and builder property.
     */
    static SpecialFieldsContribution contribution() {

        final FieldSpec tenantField = FieldSpec.builder(String.class, TENANT_ID_FIELD, Modifier.PRIVATE)
            .addAnnotation(TENANT_ID)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
        final MethodSpec tenantGetter = MethodSpec.methodBuilder(TENANT_ID_GETTER)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $L", TENANT_ID_FIELD)
            .build();
        final PropertyDescriptor tenantProperty = new PropertyDescriptor(TENANT_ID_FIELD, TypeName.get(String.class),
            List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()), false, false, false, null);
        return new SpecialFieldsContribution(List.of(tenantField), List.of(tenantGetter), List.of(tenantProperty),
            List.of());
    }

    /**
     * Returns the column the tenant discriminator is stored in, for the
     * migration that creates the entity's table.
     *
     * <p>
     * The same column every store names: Hibernate stamps the current tenant on
     * every row it inserts, and a row with no tenant would be visible to none.
     * </p>
     *
     * @return the {@code tenant_id} column.
     */
    static SpecialColumn column() {

        return RelationalTenantColumn.column();
    }
}
