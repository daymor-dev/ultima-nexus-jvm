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

import java.util.StringJoiner;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

/**
 * Emits the PostgreSQL full-text search column and read-only
 * getter when {@code @Schema(searchable = ...)} is declared.
 *
 * <p>
 * The generator writes a {@code tsvector} column backed by a
 * {@code GENERATED ALWAYS AS (to_tsvector(...)) STORED}
 * expression over the listed fields. The column is mapped with
 * {@code insertable = false} and {@code updatable = false} so
 * Hibernate treats it as read-only — PostgreSQL computes and
 * maintains the value.
 * </p>
 *
 * <p>
 * The matching {@code GIN} (or caller-specified) index is NOT
 * emitted via {@code @Table(indexes = @Index(options = "USING
 * GIN"))} because JPA's {@code Index#options()} is appended
 * AFTER the column list, producing an invalid PostgreSQL
 * {@code CREATE INDEX ... (column) USING GIN} statement. Index
 * creation is handled at runtime by
 * {@code FullTextSearchAdditionalMappingContributor} in
 * {@code spring-data-filter}, which scans the in-flight metadata
 * for {@code tsvector}-typed columns and registers a hand-written
 * {@code AuxiliaryDatabaseObject} per match.
 * </p>
 *
 * {@snippet :
 *
 * FullTextSearchGenerator.addField(builder, config.schemaConfig().fullTextSearch());
 * FullTextSearchGenerator.addGetter(builder);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FullTextSearchGenerator {

    /** The generated tsvector field / Java property name. */
    public static final String SEARCH_VECTOR_FIELD = "searchVector";

    /** The generated tsvector column name. */
    public static final String SEARCH_VECTOR_COLUMN = "search_vector";

    /** The PostgreSQL column type holding the search vector. */
    private static final String TSVECTOR_TYPE = "tsvector";

    /** The PostgreSQL text search configuration used in {@code to_tsvector}. */
    private static final String TS_CONFIGURATION = "english";

    /** The JPA persistence package name. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The JSpecify annotations package. */
    private static final String JSPECIFY_ANNOTATIONS = "org.jspecify.annotations";

    /** The {@code Nullable} annotation simple name. */
    private static final String NULLABLE_SIMPLE = "Nullable";

    /** The {@code name} annotation member. */
    private static final String NAME_MEMBER = "name";

    /** The {@code columnDefinition} annotation member on {@link jakarta.persistence.Column}. */
    private static final String COLUMN_DEFINITION_MEMBER = "columnDefinition";

    /** JPA {@code @Column} annotation. */
    private static final ClassName JPA_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /** JPA {@code @Basic} annotation. */
    private static final ClassName JPA_BASIC = ClassName.get(JAKARTA_PERSISTENCE, "Basic");

    /** JPA {@code FetchType} enum. */
    private static final ClassName JPA_FETCH_TYPE = ClassName.get(JAKARTA_PERSISTENCE, "FetchType");

    /** The {@code @Nullable} annotation. */
    private static final ClassName NULLABLE = ClassName.get(JSPECIFY_ANNOTATIONS, NULLABLE_SIMPLE);

    private FullTextSearchGenerator() {

        // Not instantiable
    }

    /**
     * Appends the tsvector field to the entity type spec.
     *
     * @param builder        the type spec builder
     * @param fullTextSearch the full-text search config
     */
    public static
        void addField(final TypeSpec.Builder builder, final SchemaConfig.FullTextSearchConfig fullTextSearch) {

        if (fullTextSearch.isEmpty()) {

            return;
        }

        // The mapping names only the column's type; the generation expression belongs to the migration
        // (buildColumnDefinition). Hibernate 7 validates a column by its declared type cut at the first
        // '(', so "tsvector GENERATED ALWAYS AS (...)" can never equal the database's "tsvector".
        final AnnotationSpec column = AnnotationSpec.builder(JPA_COLUMN)
            .addMember(NAME_MEMBER, "$S", SEARCH_VECTOR_COLUMN)
            .addMember(COLUMN_DEFINITION_MEMBER, "$S", TSVECTOR_TYPE)
            .addMember("insertable", "$L", false)
            .addMember("updatable", "$L", false)
            .build();

        final AnnotationSpec basic
            = AnnotationSpec.builder(JPA_BASIC).addMember("fetch", "$T.$L", JPA_FETCH_TYPE, "LAZY").build();

        builder.addField(FieldSpec.builder(String.class, SEARCH_VECTOR_FIELD, Modifier.PRIVATE)
            .addAnnotation(column)
            .addAnnotation(basic)
            .addAnnotation(NULLABLE)
            .build());
    }

    /**
     * Appends the read-only getter for the tsvector field.
     *
     * @param builder the type spec builder
     */
    public static void addGetter(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("getSearchVector")
            .addAnnotation(NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $L", SEARCH_VECTOR_FIELD)
            .build());
    }

    /**
     * Builds the column's DDL definition — the generated
     * {@code tsvector} expression the entity declares and the
     * migration has to create.
     *
     * <p>
     * Shared with the migration path so both sides emit one
     * definition: an entity column the migration omits makes every
     * read of that table fail against a migrated schema.
     * </p>
     *
     * @param  fullTextSearch the full-text search config.
     * @return                the column's SQL type and generation
     *                        expression.
     */
    public static String buildColumnDefinition(final SchemaConfig.FullTextSearchConfig fullTextSearch) {

        final StringJoiner fieldsExpression = new StringJoiner(" || ' ' || ");

        for (final String fieldName: fullTextSearch.fields()) {

            fieldsExpression.add("coalesce(" + NamingConventions.toSnakeCase(fieldName) + ", '')");
        }
        return TSVECTOR_TYPE
            + " GENERATED ALWAYS AS (to_tsvector('"
            + TS_CONFIGURATION
            + "', "
            + fieldsExpression
            + ")) STORED";
    }
}
