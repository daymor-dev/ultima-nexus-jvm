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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;

import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;

/**
 * The tenant discriminator of a row-level {@code @TenantScoped} entity: one column, one name, on every store.
 *
 * <p>
 * Hibernate fills its {@code @TenantId} field into this column; the Spring Data JDBC and jOOQ adapters write and
 * compare it themselves. Every store therefore names it {@value #COLUMN_NAME}, stores it as {@value #SQL_TYPE} and
 * declares it {@code NOT NULL}: a row with no tenant would be visible to none. On Spring Data JDBC the property is
 * insert-only, so the tenant is written when the row is created and never by a later write, and it stays out of the
 * builder, the constructors and the equality, as the soft-delete flag does: the model never sees it.
 * </p>
 *
 * {@snippet :
 *
 * builder.addField(RelationalTenantColumn.field(tenantMarker, insertOnly, column));
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalSoftDeleteField
 * @since  0.9.0
 */
public final class RelationalTenantColumn {

    /** The property holding the tenant. */
    public static final String PROPERTY = "tenantId";

    /** The column holding the tenant. */
    public static final String COLUMN_NAME = "tenant_id";

    /** The SQL type of the column: a {@code String} field's default length. */
    public static final String SQL_TYPE = "varchar(255)";

    private RelationalTenantColumn() {

        // Not instantiable
    }

    /**
     * Declares the insert-only tenant field of a Spring Data relational entity.
     *
     * @param  marker     the runtime's tenant-column marker annotation.
     * @param  insertOnly the vendor's insert-only property annotation.
     * @param  column     the vendor's column-mapping annotation.
     * @return            the field.
     */
    public static FieldSpec field(final ClassName marker, final ClassName insertOnly, final ClassName column) {

        return FieldSpec.builder(String.class, PROPERTY, Modifier.PRIVATE)
            .addAnnotation(marker)
            .addAnnotation(insertOnly)
            .addAnnotation(AnnotationSpec.builder(column).addMember("value", "$S", COLUMN_NAME).build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    /**
     * Returns the columns a unique constraint or unique index of the entity spans on its table.
     *
     * <p>
     * Under row-level tenancy every tenant's rows share the table, so a value is unique within its tenant: a
     * constraint over the value alone would refuse a second tenant's equal value and, through the refusal, tell it
     * that the value exists in another tenant. The tenant column therefore leads every such constraint, unless the
     * declaration already names it. A schema-per-tenant or non-tenant table keeps the columns as declared.
     * </p>
     *
     * {@snippet :
     *
     * List<String> columns = RelationalTenantColumn.uniquePerTenant(scope, List.of("code"));
     * // [tenantId, code] under row-level tenancy, [code] otherwise
     * }
     *
     * @param  scope   the entity's tenant scope.
     * @param  columns the declared columns, by field or column name.
     * @return         the columns the constraint spans.
     */
    public static List<String> uniquePerTenant(final TenantScope scope, final List<String> columns) {

        if (!scope.emitsDiscriminatorColumn() || columns.contains(PROPERTY) || columns.contains(COLUMN_NAME)) {

            return columns;
        }
        final List<String> scoped = new ArrayList<>(columns.size() + 1);
        scoped.add(PROPERTY);
        scoped.addAll(columns);

        return List.copyOf(scoped);
    }

    /**
     * Declares the tenant column the migration of a tenant-scoped table creates.
     *
     * @return the special column.
     */
    public static SpecialColumn column() {

        return new SpecialColumn(COLUMN_NAME, SQL_TYPE, false);
    }
}
