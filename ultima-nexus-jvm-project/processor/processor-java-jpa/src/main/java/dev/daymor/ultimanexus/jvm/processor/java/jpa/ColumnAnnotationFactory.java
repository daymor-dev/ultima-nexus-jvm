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

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

/**
 * Builds and rewrites {@code @jakarta.persistence.Column}
 * annotations for generated scalar entity fields.
 *
 * <p>
 * Extracted from {@link ScalarFieldBuilder} to keep the main
 * builder focused on annotation-propagation orchestration while
 * this factory owns the {@code @Column} attribute logic —
 * nullability, uniqueness, length, check constraints, and
 * secondary-table routing.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec column
 *     = ColumnAnnotationFactory.buildInferred(property, autoUnique, sizeMax, checks, "details_table");
 *
 * if (column != null) {
 *
 *     fieldBuilder.addAnnotation(column);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ColumnAnnotationFactory {

    /** The {@code @Column} annotation. */
    private static final ClassName JPA_COLUMN = ClassName.get("jakarta.persistence", "Column");

    /** The {@code @Column.name} member name. */
    private static final String NAME_MEMBER = "name";

    /** The {@code @Column.table} member name. */
    private static final String TABLE_MEMBER = "table";

    /** The {@code @Column.nullable} member name. */
    private static final String NULLABLE_MEMBER = "nullable";

    /** The {@code @Column.unique} member name. */
    private static final String UNIQUE_MEMBER = "unique";

    /** The {@code @Column.length} member name. */
    private static final String LENGTH_MEMBER = "length";

    /** The {@code @Column.check} member name. */
    private static final String CHECK_MEMBER = "check";

    /** The boolean literal {@code "false"}. */
    private static final String FALSE_LITERAL = "false";

    /** The JavaPoet literal format. */
    private static final String LITERAL_FORMAT = "$L";

    /** The JavaPoet string-literal format. */
    private static final String STRING_FORMAT = "$S";

    private ColumnAnnotationFactory() {}

    /**
     * Builds a {@code @Column} annotation from the inferred
     * attributes of a property, or returns {@code null} when no
     * attribute is set (in which case no {@code @Column} should
     * be emitted on the field).
     *
     * @param  property       the property descriptor
     * @param  autoUnique     whether to emit {@code unique = true}
     * @param  sizeMax        the {@code length} from a
     *                        {@code @Size(max = N)} annotation, or
     *                        {@code -1} when absent
     * @param  columnChecks   column-level check constraints
     * @param  secondaryTable the secondary table name this column
     *                        routes to; empty means "primary table"
     * @return                the inferred {@code @Column} or
     *                        {@code null} if nothing was inferred
     */
    static @Nullable AnnotationSpec buildInferred(
        final PropertyDescriptor property, final boolean autoUnique, final int sizeMax,
        final List<SchemaConfig.CheckConstraintDefinition> columnChecks, final String secondaryTable) {

        final AnnotationSpec.Builder columnBuilder = AnnotationSpec.builder(JPA_COLUMN);
        boolean addColumn = false;
        final String columnName = NamingConventions.toSnakeCase(property.fieldName());

        if (SqlIdentifiers.isReserved(columnName)) {

            columnBuilder.addMember(NAME_MEMBER, STRING_FORMAT, SqlIdentifiers.quoteForJpa(columnName));
            addColumn = true;
        }

        if (!property.isNullable()) {

            columnBuilder.addMember(NULLABLE_MEMBER, FALSE_LITERAL);
            addColumn = true;
        }

        if (autoUnique) {

            columnBuilder.addMember(UNIQUE_MEMBER, LITERAL_FORMAT, true);
            addColumn = true;
        }

        if (sizeMax > 0) {

            columnBuilder.addMember(LENGTH_MEMBER, LITERAL_FORMAT, sizeMax);
            addColumn = true;
        }

        for (final SchemaConfig.CheckConstraintDefinition check: columnChecks) {

            columnBuilder.addMember(CHECK_MEMBER, LITERAL_FORMAT,
                EntityAnnotationBuilder.buildCheckConstraintAnnotation(check));
            addColumn = true;
        }

        if (!secondaryTable.isEmpty()) {

            columnBuilder.addMember(TABLE_MEMBER, STRING_FORMAT, secondaryTable);
            addColumn = true;
        }

        if (addColumn) {

            return columnBuilder.build();
        }
        return null;
    }

    /**
     * Returns the given {@code @Column} annotation with its
     * {@code table} attribute set to the given secondary table
     * name. A user-supplied {@code table} attribute always wins
     * over {@code secondaryTable}; an empty {@code secondaryTable}
     * returns the original annotation unchanged.
     *
     * @param  column         the existing {@code @Column} spec
     * @param  secondaryTable the secondary table name to inject,
     *                        or empty
     * @return                the annotation with {@code table}
     *                        merged in
     */
    static AnnotationSpec withSecondaryTable(final AnnotationSpec column, final String secondaryTable) {

        if (secondaryTable.isEmpty() || column.members.containsKey(TABLE_MEMBER)) {

            return column;
        }
        final AnnotationSpec.Builder rebuilt = column.toBuilder();
        rebuilt.addMember(TABLE_MEMBER, STRING_FORMAT, secondaryTable);
        return rebuilt.build();
    }

    /**
     * Returns a {@code @Column} that quotes the field's derived column name
     * when that name collides with a SQL reserved word, or {@code null} when
     * no quoting is needed.
     *
     * <p>
     * The migration DDL quotes a reserved column name, so a mapping that does
     * not quote the same name addresses a different column: the table is
     * created with {@code "precision"} and every statement Hibernate writes
     * names {@code precision}. Under {@code ddl-auto} Hibernate creates the
     * unquoted column itself and the mismatch is invisible, which is exactly
     * where it stops being caught.
     * </p>
     *
     * @param  fieldName the Java field name the column is derived from.
     * @return           the quoting {@code @Column}, or {@code null} when the
     *                   derived name is not reserved.
     */
    static @Nullable AnnotationSpec quotingColumnFor(final String fieldName) {

        final String columnName = NamingConventions.toSnakeCase(fieldName);

        if (!SqlIdentifiers.isReserved(columnName)) {

            return null;
        }
        return AnnotationSpec.builder(JPA_COLUMN)
            .addMember(NAME_MEMBER, STRING_FORMAT, SqlIdentifiers.quoteForJpa(columnName))
            .build();
    }
}
