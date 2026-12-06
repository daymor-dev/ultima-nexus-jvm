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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * The column type a mapped attribute resolves to, from its Java type and the
 * mapping annotations on it.
 *
 * <p>
 * A declared column definition names the database type while the attribute
 * keeps its Java type's family, because the provider reads the column's JDBC
 * type from the attribute and its DDL type from the definition. A JSON type
 * code stores the attribute as a {@code jsonb} document, an enumerated
 * attribute is text by name or a small integer by ordinal, and a text
 * attribute takes the width its {@code @Column(length)} declares.
 * </p>
 *
 * {@snippet :
 *
 * SchemaSnapshot.Column column = MappedColumnTypes.of(field.type, field.annotations);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MappedColumnTypes {

    /** The {@code columnDefinition} member of {@code @Column}. */
    private static final String COLUMN_DEFINITION = "columnDefinition";

    /** The {@code length} member of {@code @Column}. */
    private static final String LENGTH = "length";

    /** The type code storing an attribute as a JSON document. */
    private static final String JSON_TYPE_CODE = "JSON";

    /** The enumeration storage by constant name. */
    private static final String BY_NAME = "STRING";

    /** The text type. */
    private static final ClassName STRING = ClassName.get(String.class);

    /** The column of a JSON document. */
    private static final SchemaSnapshot.Column JSON_DOCUMENT = JavaColumnTypes.column("jsonb", SqlTypeFamily.JSON);

    /** The column of an enumerated attribute stored by ordinal. */
    private static final SchemaSnapshot.Column ORDINAL = JavaColumnTypes.column("smallint", SqlTypeFamily.SMALLINT);

    /** The column of an unbounded text attribute. */
    private static final SchemaSnapshot.Column LARGE_TEXT = JavaColumnTypes.column("text", SqlTypeFamily.TEXT);

    private MappedColumnTypes() {

        // Not instantiable
    }

    /**
     * Returns the column an attribute maps to.
     *
     * @param  type        the attribute's type, or a collection's element type.
     * @param  annotations the mapping annotations on the attribute.
     * @return             the column, or {@code null} when the provider has no
     *                     column for the type and the mapping declares none.
     */
    static SchemaSnapshot.@Nullable Column of(final TypeName type, final List<AnnotationSpec> annotations) {

        final @Nullable AnnotationSpec column = MappingAnnotations.find(annotations, MappingAnnotations.COLUMN);
        final String definition = MappingAnnotations.string(column, COLUMN_DEFINITION);
        final SchemaSnapshot.@Nullable Column inferred = inferred(type, annotations, column);

        if (definition.isEmpty()) {

            return inferred;
        }

        if (inferred == null) {

            return JavaColumnTypes.column(definition, SqlTypeFamily.OTHER);
        }
        return JavaColumnTypes.column(definition, inferred.family());
    }

    private static SchemaSnapshot.@Nullable Column inferred(
        final TypeName type, final List<AnnotationSpec> annotations, final @Nullable AnnotationSpec column) {

        if (isJsonDocument(annotations)) {

            return JSON_DOCUMENT;
        }
        return declaredOrDefault(type, annotations, column);
    }

    private static boolean isJsonDocument(final List<AnnotationSpec> annotations) {

        final @Nullable AnnotationSpec typeCode
            = MappingAnnotations.find(annotations, MappingAnnotations.JDBC_TYPE_CODE);
        return JSON_TYPE_CODE.equals(MappingAnnotations.constant(typeCode, MappingAnnotations.VALUE));
    }

    private static SchemaSnapshot.@Nullable Column declaredOrDefault(
        final TypeName type, final List<AnnotationSpec> annotations, final @Nullable AnnotationSpec column) {

        final @Nullable AnnotationSpec enumerated = MappingAnnotations.find(annotations, MappingAnnotations.ENUMERATED);

        if (enumerated != null) {

            return enumColumn(enumerated, column);
        }

        if (STRING.equals(type.withoutAnnotations())) {

            return textColumn(annotations, column);
        }
        return JavaColumnTypes.of(type);
    }

    private static
        SchemaSnapshot.Column enumColumn(final AnnotationSpec enumerated, final @Nullable AnnotationSpec column) {

        if (BY_NAME.equals(MappingAnnotations.constant(enumerated, MappingAnnotations.VALUE))) {

            return JavaColumnTypes.text(lengthOf(column));
        }
        return ORDINAL;
    }

    private static SchemaSnapshot.Column textColumn(
        final List<AnnotationSpec> annotations, final @Nullable AnnotationSpec column) {

        if (MappingAnnotations.has(annotations, MappingAnnotations.LOB)) {

            return LARGE_TEXT;
        }
        return JavaColumnTypes.text(lengthOf(column));
    }

    private static int lengthOf(final @Nullable AnnotationSpec column) {

        final String declared = MappingAnnotations.raw(column, LENGTH);

        if (declared.isEmpty()) {

            return JavaColumnTypes.DEFAULT_LENGTH;
        }

        try {

            return Integer.parseInt(declared);
        } catch (final NumberFormatException expression) {

            return JavaColumnTypes.DEFAULT_LENGTH;
        }
    }
}
