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
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Builds JPA {@code @ElementCollection} fields for generated
 * entity classes when a record component is typed as a simple
 * value collection ({@code Set}, {@code List}, or
 * {@code Collection} of JDK / enum element types).
 *
 * <p>
 * This builder emits, for every detected component:
 * </p>
 * <ul>
 * <li>{@code @ElementCollection} (default {@code LAZY} fetch,
 * per JPA spec — no explicit emission)</li>
 * <li>{@code @CollectionTable(name = "{owner}_{field}",
 * joinColumns = @JoinColumn(name = "{owner}_id"))}</li>
 * <li>{@code @Column(name = "{singular_field}",
 * nullable = false[, length = N])}</li>
 * <li>{@code @Enumerated(EnumType.STRING)} when the element is
 * an enum (Hibernate 7 still defaults to {@code ORDINAL} per the
 * JPA spec — explicit emission is required for portability)</li>
 * <li>{@code @OrderColumn(name = "{field}_order")} when the
 * declared collection is {@code List&lt;T&gt;} — converts bag
 * semantics into element-wise DML and avoids the Hibernate
 * "delete-all, re-insert-all" trap</li>
 * </ul>
 *
 * <p>
 * User-provided annotations (any detected by
 * {@code ElementCollectionResolver}'s exclusion rules) cause
 * detection to bail out before this builder is consulted.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec field = ElementCollectionFieldBuilder.build(property, descriptor, "company", Modifier.PRIVATE);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ElementCollectionFieldBuilder {

    /** The JPA persistence package name. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** JPA {@code @ElementCollection}. */
    private static final ClassName JPA_ELEMENT_COLLECTION = ClassName.get(JAKARTA_PERSISTENCE, "ElementCollection");

    /** JPA {@code @CollectionTable}. */
    private static final ClassName JPA_COLLECTION_TABLE = ClassName.get(JAKARTA_PERSISTENCE, "CollectionTable");

    /** JPA {@code @JoinColumn}. */
    private static final ClassName JPA_JOIN_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "JoinColumn");

    /** JPA {@code @Column}. */
    private static final ClassName JPA_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /** JPA {@code @Enumerated}. */
    private static final ClassName JPA_ENUMERATED = ClassName.get(JAKARTA_PERSISTENCE, "Enumerated");

    /** The JPA {@code EnumType} enum. */
    private static final ClassName JPA_ENUM_TYPE = ClassName.get(JAKARTA_PERSISTENCE, "EnumType");

    /** JPA {@code @OrderColumn}. */
    private static final ClassName JPA_ORDER_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "OrderColumn");

    /** {@code @Size} from Jakarta Validation. */
    private static final ClassName JAKARTA_SIZE = ClassName.get("jakarta.validation.constraints", "Size");

    /** Annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** Annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** Boolean literal {@code "false"}. */
    private static final String FALSE_LITERAL = "false";

    /** JavaPoet {@code $T.$L} format. */
    private static final String TYPE_LITERAL_FORMAT = "$T.$L";

    private ElementCollectionFieldBuilder() {}

    /**
     * Builds a JPA {@code @ElementCollection} field from the
     * given descriptor.
     *
     * @param  property    the property descriptor for the record
     *                     component
     * @param  descriptor  the detected element-collection shape
     * @param  tableName   the owning entity's table name
     *                     (snake_case)
     * @param  fieldAccess the field access modifier
     * @return             the generated field spec
     */
    public static FieldSpec build(
        final PropertyDescriptor property, final ElementCollectionDescriptor descriptor, final String tableName,
        final Modifier fieldAccess) {

        final String collectionTableName = collectionTableName(tableName, property.fieldName());
        final String joinColumnName = ownerColumnName(tableName);
        final String valueColumnName = valueColumnName(property.fieldName());

        final FieldSpec.Builder fieldBuilder = FieldSpec.builder(property.type(), property.fieldName(), fieldAccess)
            .addAnnotation(JPA_ELEMENT_COLLECTION)
            .addAnnotation(buildCollectionTableAnnotation(collectionTableName, joinColumnName));

        propagateUserAnnotations(property, fieldBuilder);
        fieldBuilder.addAnnotation(buildColumnAnnotation(valueColumnName, property));

        if (descriptor.elementIsEnum()) {

            fieldBuilder.addAnnotation(AnnotationSpec.builder(JPA_ENUMERATED)
                .addMember(VALUE_MEMBER, TYPE_LITERAL_FORMAT, JPA_ENUM_TYPE, "STRING")
                .build());
        }

        if (descriptor.collectionKind() == ElementCollectionDescriptor.CollectionKind.LIST) {

            fieldBuilder.addAnnotation(AnnotationSpec.builder(JPA_ORDER_COLUMN)
                .addMember(NAME_MEMBER, "$S", orderColumnName(property.fieldName()))
                .build());
        }
        return fieldBuilder.build();
    }

    /**
     * Returns the table a collection of simple values is kept in:
     * {@code <owner-table>_<field>}.
     *
     * @param  ownerTable the owning entity's table.
     * @param  fieldName  the collection field.
     * @return            the collection table.
     */
    static String collectionTableName(final String ownerTable, final String fieldName) {

        return ownerTable + "_" + NamingConventions.toSnakeCase(fieldName);
    }

    /**
     * Returns the column a collection table references its owning row by:
     * {@code <owner-table>_id}.
     *
     * @param  ownerTable the owning entity's table.
     * @return            the owner column.
     */
    static String ownerColumnName(final String ownerTable) {

        return ownerTable + "_id";
    }

    /**
     * Returns the column holding one element: the singular of the field.
     *
     * @param  fieldName the collection field.
     * @return           the value column.
     */
    static String valueColumnName(final String fieldName) {

        return singularize(NamingConventions.toSnakeCase(fieldName));
    }

    /**
     * Returns the column holding an element's position in a list:
     * {@code <field>_order}.
     *
     * @param  fieldName the collection field.
     * @return           the order column.
     */
    static String orderColumnName(final String fieldName) {

        return NamingConventions.toSnakeCase(fieldName) + "_order";
    }

    private static AnnotationSpec buildCollectionTableAnnotation(final String tableName, final String joinColumnName) {

        final AnnotationSpec joinColumn
            = AnnotationSpec.builder(JPA_JOIN_COLUMN).addMember(NAME_MEMBER, "$S", joinColumnName).build();
        return AnnotationSpec.builder(JPA_COLLECTION_TABLE)
            .addMember(NAME_MEMBER, "$S", tableName)
            .addMember("joinColumns", "$L", joinColumn)
            .build();
    }

    private static AnnotationSpec buildColumnAnnotation(final String columnName, final PropertyDescriptor property) {

        final AnnotationSpec.Builder columnBuilder
            = AnnotationSpec.builder(JPA_COLUMN).addMember(NAME_MEMBER, "$S", columnName);
        columnBuilder.addMember("nullable", FALSE_LITERAL);

        final int sizeMax = findSizeMax(property);

        if (sizeMax > 0) {

            columnBuilder.addMember("length", "$L", sizeMax);
        }
        return columnBuilder.build();
    }

    private static int findSizeMax(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (AnnotationSpecs.hasSimpleName(annotation, JAKARTA_SIZE)) {

                return extractSizeMax(annotation);
            }
        }
        return -1;
    }

    private static int extractSizeMax(final AnnotationSpec sizeAnnotation) {

        for (final Map.Entry<String, List<CodeBlock>> entry: sizeAnnotation.members.entrySet()) {

            if (!"max".equals(entry.getKey())) {

                continue;
            }

            for (final CodeBlock block: entry.getValue()) {

                try {

                    return Integer.parseInt(block.toString().trim());
                } catch (final NumberFormatException ignored) {

                    return -1;
                }
            }
        }
        return -1;
    }

    private static
        void propagateUserAnnotations(final PropertyDescriptor property, final FieldSpec.Builder fieldBuilder) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (!AnnotationSpecs.hasSimpleName(annotation, JPA_COLUMN)) {

                fieldBuilder.addAnnotation(annotation);
            }
        }
    }

    /**
     * Returns a naive singular form of the given snake-case word
     * by stripping a trailing {@code "s"} when the word is
     * longer than one character; otherwise returns it unchanged.
     *
     * @param  word the snake-case word
     * @return      the singularized form
     */
    private static String singularize(final String word) {

        if (word.length() > 1 && word.endsWith("s")) {

            return word.substring(0, word.length() - 1);
        }
        return word;
    }
}
