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
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityClassGenerator} PostgreSQL
 * full-text search support — mapping the read-only
 * {@code tsvector} column whose {@code GENERATED ALWAYS AS ... STORED}
 * expression the migration declares, and the read-only getter when {@code @Schema(searchable = ...)} is
 * declared. The matching {@code GIN} index is created at runtime
 * by the framework's Hibernate contributor and is therefore not
 * asserted here.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorFullTextSearchTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The source type name. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, "Article");

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "ArticleEntity";

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded annotation packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The table name. */
    private static final String TABLE_NAME = "article";

    /** The no-inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The default discriminator column. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** The tsvector column literal expected on generated entities. */
    private static final String TSVECTOR_COLUMN_LITERAL = "\"search_vector\"";

    /** The {@code @Column} marker. */
    private static final String COLUMN_ANNOTATION = "@Column";

    /** The read-only getter signature. */
    private static final String GETTER_SIGNATURE = "public String getSearchVector()";

    /** The {@code title} record-component name. */
    private static final String TITLE_FIELD = "title";

    /** A second searchable field. */
    private static final String BODY_FIELD = "body";

    private EntityGeneratorConfig createConfig(final SchemaConfig schemaConfig) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(List.<PropertyDescriptor>of())
            .detections(new AutoDetections(schemaConfig, BusinessKeyConfig.EMPTY, Map.of(), Map.of(),
                PersistenceConfig.EMPTY, CachedConfig.disabled()))
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    @Test
    void shouldEmitTsvectorColumnWhenSearchableConfigured() {

        // Arrange
        final SchemaConfig schema = new SchemaConfig(List.of(), List.of(), List.of(), Map.of(),
            new SchemaConfig.FullTextSearchConfig(List.of(TITLE_FIELD, BODY_FIELD)));

        // Act
        final JavaFile result = new EntityClassGenerator(createConfig(schema)).generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains(COLUMN_ANNOTATION);
        assertThat(code).contains(TSVECTOR_COLUMN_LITERAL);
        assertThat(code).as("the mapping names the type only, so Hibernate's schema validation can match it")
            .contains("columnDefinition = \"tsvector\"")
            .doesNotContain("GENERATED ALWAYS AS");
        assertThat(code).contains("insertable = false");
        assertThat(code).contains("updatable = false");
    }

    @Test
    void shouldGenerateVectorFromEverySearchableFieldWhenBuildingMigrationColumn() {

        // Arrange
        final SchemaConfig.FullTextSearchConfig fullText
            = new SchemaConfig.FullTextSearchConfig(List.of(TITLE_FIELD, BODY_FIELD));

        // Act
        final String definition = FullTextSearchGenerator.buildColumnDefinition(fullText);

        // Assert
        assertThat(definition).isEqualTo("tsvector GENERATED ALWAYS AS (to_tsvector('english', "
            + "coalesce(title, '') || ' ' || coalesce(body, ''))) STORED");
    }

    @Test
    void shouldNotEmitGinIndexAnnotation() {

        // Arrange — the GIN index is created at runtime by
        // FullTextSearchAdditionalMappingContributor, so the
        // generator must NOT emit @Index(options = "USING GIN")
        // (which would produce invalid PostgreSQL DDL).
        final SchemaConfig schema = new SchemaConfig(List.of(), List.of(), List.of(), Map.of(),
            new SchemaConfig.FullTextSearchConfig(List.of(TITLE_FIELD)));

        // Act
        final String code = new EntityClassGenerator(createConfig(schema)).generate().toString();

        // Assert
        assertThat(code).doesNotContain("USING GIN");
        assertThat(code).doesNotContain("idx_article_search_vector");
    }

    @Test
    void shouldEmitReadOnlyGetterWhenSearchableConfigured() {

        // Arrange
        final SchemaConfig schema = new SchemaConfig(List.of(), List.of(), List.of(), Map.of(),
            new SchemaConfig.FullTextSearchConfig(List.of(TITLE_FIELD)));

        // Act
        final String code = new EntityClassGenerator(createConfig(schema)).generate().toString();

        // Assert
        assertThat(code).contains(GETTER_SIGNATURE);
        assertThat(code).contains("return searchVector");
    }

    @Test
    void shouldSnakeCaseCamelCaseFieldsInExpression() {

        // Arrange
        final SchemaConfig.FullTextSearchConfig fullText
            = new SchemaConfig.FullTextSearchConfig(List.of("articleTitle", "articleBody"));

        // Act
        final String definition = FullTextSearchGenerator.buildColumnDefinition(fullText);

        // Assert
        assertThat(definition).contains("coalesce(article_title, '')").contains("coalesce(article_body, '')");
    }

    @Test
    void shouldNotEmitTsvectorWhenSearchableEmpty() {

        // Arrange

        // Act
        final String code = new EntityClassGenerator(createConfig(SchemaConfig.EMPTY)).generate().toString();

        // Assert
        assertThat(code).doesNotContain(TSVECTOR_COLUMN_LITERAL);
        assertThat(code).doesNotContain("tsvector");
        assertThat(code).doesNotContain(GETTER_SIGNATURE);
    }

    @Test
    void shouldNotAddSearchVectorToEntityBuilder() {

        // Arrange
        final SchemaConfig schema = new SchemaConfig(List.of(), List.of(), List.of(), Map.of(),
            new SchemaConfig.FullTextSearchConfig(List.of(TITLE_FIELD)));

        // Act
        final String code = new EntityClassGenerator(createConfig(schema)).generate().toString();

        // Assert — builder must not expose searchVector (read-only generated column)
        assertThat(code).doesNotContain("public Builder searchVector");
        assertThat(code).doesNotContain(".searchVector(");
    }
}
