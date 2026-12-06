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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Decides where the generated JPA mapping declares a value unique, so that the schema Hibernate creates from the
 * mapping enforces the same uniqueness as the generated migration.
 *
 * <p>
 * A row-level {@code @TenantScoped} table holds every tenant's rows, so a value is unique within its tenant. A
 * column-level {@code @Column(unique = true)} cannot say that: it constrains the column alone, so a second tenant's
 * equal value is refused, and the refusal tells that tenant the value exists elsewhere. Under row-level tenancy every
 * unique is therefore declared on the table, led by the tenant column: the declared unique constraints, the unique
 * indexes, the single-field business key and a field the author mapped with {@code @Column(unique = true)}. A
 * schema-per-tenant or non-tenant entity keeps its uniques where they were declared.
 * </p>
 *
 * {@snippet :
 *
 * List<SchemaConfig.UniqueConstraintDefinition> table = TenantUniqueness.tableConstraints(config);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TenantUniqueness {

    /** The JPA column annotation. */
    private static final ClassName JPA_COLUMN = ClassName.get("jakarta.persistence", "Column");

    /** The diagnostic for a cached business key on a row-level tenant-scoped entity. */
    private static final String CACHED_KEY_REFUSAL
        = "@BusinessKey(cached = true) cannot be combined with row-level @TenantScoped: Hibernate caches lookups "
            + "only by a natural id, which it makes unique across every tenant's rows, while a tenant-scoped business "
            + "key is unique within its tenant. The key is therefore looked up by a query confined to the current "
            + "tenant, which the natural-id cache never serves. Remove cached = true.";

    /** The {@code @Column} member naming the table the column is stored in. */
    private static final String TABLE_MEMBER = "table";

    /** The {@code @Column} member making the column unique. */
    private static final String UNIQUE_MEMBER = "unique";

    /** The {@code @Column} member renaming the column. */
    private static final String NAME_MEMBER = "name";

    private TenantUniqueness() {

        // Not instantiable
    }

    /**
     * Returns whether a unique of this entity must be declared on the table, led by the tenant column.
     *
     * @param  scope the entity's tenant scope.
     * @return       {@code true} under row-level tenancy.
     */
    static boolean perTenant(final TenantScope scope) {

        return scope.emitsDiscriminatorColumn();
    }

    /**
     * Returns why the entity's business key cannot be cached, or {@code null} when it can.
     *
     * <p>
     * Hibernate caches natural-id lookups only for a Hibernate natural id, which Hibernate makes unique across the
     * whole table. A row-level tenant-scoped business key is unique within its tenant instead, so it is not mapped as
     * a natural id and is looked up by a query the tenant filter confines; a cache asked for on it would never be
     * used.
     * </p>
     *
     * @param  scope       the entity's tenant scope.
     * @param  businessKey the entity's business key.
     * @return             the refusal, or {@code null}.
     */
    static @Nullable String cachedBusinessKeyRefusal(final TenantScope scope, final BusinessKeyConfig businessKey) {

        if (!perTenant(scope) || !businessKey.cached()) {

            return null;
        }
        return CACHED_KEY_REFUSAL;
    }

    /**
     * Returns why each column-level unique the entity cannot hold under row-level tenancy is refused.
     *
     * <p>
     * Under row-level tenancy a field mapped with {@code @Column(unique = true)} is declared unique on the table, led
     * by the tenant column, which only the owner table has. A field stored in a secondary table, by
     * {@code @InSecondaryTable} or {@code @Column(table = ...)}, would make that constraint span two tables, which no
     * table can hold.
     * </p>
     *
     * @param  scope the entity's tenant scope.
     * @param  type  the entity declaration.
     * @return       one refusal per such field, empty when there is none.
     */
    static List<String> secondaryTableRefusals(final TenantScope scope, final SourceType type) {

        if (!perTenant(scope)) {

            return List.of();
        }
        final List<String> refusals = new ArrayList<>();

        for (final SourceProperty property: type.properties()) {

            final Optional<SourceAnnotation> column = property.annotation(JPA_COLUMN.canonicalName());
            final boolean unique = column.flatMap(found -> found.booleanValue(UNIQUE_MEMBER)).orElse(Boolean.FALSE);
            final String table = property.annotation(ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE.canonicalName())
                .flatMap(routing -> routing.stringValue("value"))
                .or(() -> column.flatMap(found -> found.stringValue(TABLE_MEMBER)))
                .orElse("");

            if (unique && !table.isEmpty()) {

                refusals.add("@Column(unique = true) on field '"
                    + property.simpleName()
                    + "' of "
                    + type.simpleName()
                    + " cannot be held by any table: under row-level @TenantScoped the unique leads with the tenant "
                    + "column, which only the owner table has, while the field is stored in the secondary table '"
                    + table
                    + "'. Keep the field in the owner table, or isolate tenants by schema with "
                    + "@TenantScoped(strategy = \"SCHEMA\").");
            }
        }
        return List.copyOf(refusals);
    }

    /**
     * Returns the property as its field is mapped: under row-level tenancy without the column-level unique an author
     * may have declared, which {@link #tableConstraints} declares per tenant instead.
     *
     * @param  property the property.
     * @param  scope    the entity's tenant scope.
     * @return          the property to map.
     */
    static PropertyDescriptor mapped(final PropertyDescriptor property, final TenantScope scope) {

        if (!perTenant(scope) || authorUniqueColumn(property) == null) {

            return property;
        }
        final List<AnnotationSpec> annotations = new ArrayList<>(property.annotations().size());

        for (final AnnotationSpec annotation: property.annotations()) {

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_COLUMN)) {

                annotations.add(withoutUnique(annotation));
            } else {

                annotations.add(annotation);
            }
        }
        return new PropertyDescriptor(property.fieldName(), property.type(), annotations, property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), property.relationship());
    }

    /**
     * Returns the unique constraints the entity's {@code @Table} declares.
     *
     * @param  scope       the entity's tenant scope.
     * @param  schema      the entity's declared schema, or {@code null} when it declares none.
     * @param  businessKey the entity's business key, or {@code null} when it has none.
     * @param  properties  the entity's properties.
     * @return             the constraints, in declaration order.
     */
    static List<SchemaConfig.UniqueConstraintDefinition> tableConstraints(
        final TenantScope scope, final @Nullable SchemaConfig schema, final @Nullable BusinessKeyConfig businessKey,
        final List<PropertyDescriptor> properties) {

        final List<SchemaConfig.UniqueConstraintDefinition> constraints = new ArrayList<>();

        if (schema != null) {

            for (final SchemaConfig.UniqueConstraintDefinition declared: schema.uniqueConstraints()) {

                constraints.add(new SchemaConfig.UniqueConstraintDefinition(declared.name(),
                    RelationalTenantColumn.uniquePerTenant(scope, declared.columns())));
            }
        }

        if (!perTenant(scope)) {

            return List.copyOf(constraints);
        }

        for (final PropertyDescriptor property: properties) {

            final AnnotationSpec authorColumn = authorUniqueColumn(property);
            final boolean singleKey = businessKey != null
                && businessKey.fieldNames().size() == 1
                && businessKey.contains(property.fieldName());

            if (authorColumn != null || singleKey) {

                addUnlessCovered(constraints,
                    RelationalTenantColumn.uniquePerTenant(scope, List.of(columnName(property))));
            }
        }
        return List.copyOf(constraints);
    }

    /**
     * Returns the columns a {@code @Table} index spans: a unique one is led by the tenant column under row-level
     * tenancy.
     *
     * @param  scope the entity's tenant scope.
     * @param  index the declared index.
     * @return       the indexed columns.
     */
    static List<String> indexColumns(final TenantScope scope, final SchemaConfig.IndexDefinition index) {

        if (!index.unique()) {

            return index.columns();
        }
        return RelationalTenantColumn.uniquePerTenant(scope, index.columns());
    }

    private static void addUnlessCovered(
        final List<SchemaConfig.UniqueConstraintDefinition> constraints, final List<String> columns) {

        for (final SchemaConfig.UniqueConstraintDefinition existing: constraints) {

            if (existing.columns().equals(columns)) {

                return;
            }
        }
        constraints.add(new SchemaConfig.UniqueConstraintDefinition("", columns));
    }

    // A @UniqueConstraint names columns by their logical name, which an author's @Column(name = ...) replaces.
    private static String columnName(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_COLUMN)) {

                final String name = memberValue(annotation, NAME_MEMBER);

                if (name != null) {

                    return name;
                }
            }
        }
        return property.fieldName();
    }

    private static @Nullable AnnotationSpec authorUniqueColumn(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_COLUMN)
                && "true".equals(memberValue(annotation, UNIQUE_MEMBER))) {

                return annotation;
            }
        }
        return null;
    }

    private static @Nullable String memberValue(final AnnotationSpec annotation, final String member) {

        final List<CodeBlock> values = annotation.members.get(member);

        if (values == null || values.isEmpty()) {

            return null;
        }
        final String literal = values.getFirst().toString();

        if (literal.length() > 1 && literal.startsWith("\"") && literal.endsWith("\"")) {

            return literal.substring(1, literal.length() - 1);
        }
        return literal;
    }

    private static AnnotationSpec withoutUnique(final AnnotationSpec column) {

        final AnnotationSpec.Builder rebuilt = column.toBuilder();
        rebuilt.members.remove(UNIQUE_MEMBER);
        return rebuilt.build();
    }
}
