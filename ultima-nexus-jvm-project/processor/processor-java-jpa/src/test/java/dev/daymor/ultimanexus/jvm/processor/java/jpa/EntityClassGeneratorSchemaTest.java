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
import org.junit.jupiter.api.Nested;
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
 * Unit tests for {@link EntityClassGenerator} {@code @Schema}
 * support — emitting {@code indexes}, {@code uniqueConstraints}
 * and {@code check} constraints on the generated
 * {@code @Table} annotation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorSchemaTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The source type name. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, "Company");

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "CompanyEntity";

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded annotation packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The table name. */
    private static final String TABLE_NAME = "company";

    /** The no-inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The default discriminator column. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** Test index name. */
    private static final String IDX_NAME = "idx_name";

    /** Test index name for status. */
    private static final String IDX_STATUS = "idx_status";

    /** Test unique constraint name for email. */
    private static final String UK_EMAIL = "uk_email";

    /** The 'name' column. */
    private static final String COL_NAME = "name";

    /** The 'status' column. */
    private static final String COL_STATUS = "status";

    /** The 'email' column. */
    private static final String COL_EMAIL = "email";

    /** The 'tenantId' column. */
    private static final String COL_TENANT_ID = "tenantId";

    /** The @Index annotation marker. */
    private static final String INDEX_ANNOTATION = "@Index";

    /** The @UniqueConstraint annotation marker. */
    private static final String UNIQUE_CONSTRAINT_ANNOTATION = "@UniqueConstraint";

    /** Test check constraint name. */
    private static final String CHK_AMOUNT = "chk_amount";

    /** Test check constraint expression (amount). */
    private static final String EXPR_AMOUNT_POSITIVE = "amount > 0";

    /** Test check constraint expression (status). */
    private static final String EXPR_STATUS_NOT_NULL = "status IS NOT NULL";

    /** The expected @Column(unique = true) marker. */
    private static final String UNIQUE_TRUE_MARKER = "unique = true";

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

    @Nested
    class IndexTests {

        @Test
        void shouldEmitSingleIndexOnTable() {

            // Arrange
            final SchemaConfig schema
                = new SchemaConfig(List.of(SchemaConfig.IndexDefinition.of(IDX_NAME, List.of(COL_NAME), false)),
                    List.of(), List.of(), Map.of(), SchemaConfig.FullTextSearchConfig.EMPTY);

            // Act
            final JavaFile result = new EntityClassGenerator(createConfig(schema)).generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(INDEX_ANNOTATION);
            assertThat(code).contains(IDX_NAME);
            assertThat(code).contains("columnList = \"name\"");
        }

        @Test
        void shouldEmitCompositeIndex() {

            // Arrange
            final SchemaConfig schema = new SchemaConfig(
                List.of(SchemaConfig.IndexDefinition.of("idx_composite", List.of(COL_NAME, COL_STATUS), false)),
                List.of(), List.of(), Map.of(), SchemaConfig.FullTextSearchConfig.EMPTY);

            // Act
            final JavaFile result = new EntityClassGenerator(createConfig(schema)).generate();

            // Assert
            assertThat(result.toString()).contains("columnList = \"name, status\"");
        }

        @Test
        void shouldEmitUniqueIndex() {

            // Arrange
            final SchemaConfig schema
                = new SchemaConfig(List.of(SchemaConfig.IndexDefinition.of(UK_EMAIL, List.of(COL_EMAIL), true)),
                    List.of(), List.of(), Map.of(), SchemaConfig.FullTextSearchConfig.EMPTY);

            // Act
            final JavaFile result = new EntityClassGenerator(createConfig(schema)).generate();

            // Assert
            assertThat(result.toString()).contains(UNIQUE_TRUE_MARKER);
        }

        @Test
        void shouldEmitMultipleIndexes() {

            // Arrange
            final SchemaConfig schema = new SchemaConfig(
                List.of(SchemaConfig.IndexDefinition.of(IDX_NAME, List.of(COL_NAME), false),
                    SchemaConfig.IndexDefinition.of(IDX_STATUS, List.of(COL_STATUS), false)),
                List.of(), List.of(), Map.of(), SchemaConfig.FullTextSearchConfig.EMPTY);

            // Act
            final String code = new EntityClassGenerator(createConfig(schema)).generate().toString();

            // Assert
            assertThat(code).contains(IDX_NAME);
            assertThat(code).contains(IDX_STATUS);
        }
    }

    @Nested
    class UniqueConstraintTests {

        @Test
        void shouldEmitUniqueConstraint() {

            // Arrange
            final SchemaConfig schema = new SchemaConfig(List.of(),
                List.of(new SchemaConfig.UniqueConstraintDefinition(UK_EMAIL, List.of(COL_EMAIL))), List.of(), Map.of(),
                SchemaConfig.FullTextSearchConfig.EMPTY);

            // Act
            final String code = new EntityClassGenerator(createConfig(schema)).generate().toString();

            // Assert
            assertThat(code).contains(UNIQUE_CONSTRAINT_ANNOTATION);
            assertThat(code).contains(UK_EMAIL);
            assertThat(code).contains(COL_EMAIL);
        }

        @Test
        void shouldEmitCompositeUniqueConstraint() {

            // Arrange
            final SchemaConfig schema = new SchemaConfig(List.of(),
                List.of(
                    new SchemaConfig.UniqueConstraintDefinition("uk_tenant_email", List.of(COL_TENANT_ID, COL_EMAIL))),
                List.of(), Map.of(), SchemaConfig.FullTextSearchConfig.EMPTY);

            // Act
            final String code = new EntityClassGenerator(createConfig(schema)).generate().toString();

            // Assert
            assertThat(code).contains(COL_TENANT_ID);
            assertThat(code).contains(COL_EMAIL);
        }
    }

    @Nested
    class CheckConstraintTests {

        @Test
        void shouldEmitTableLevelCheck() {

            // Arrange
            final SchemaConfig schema = new SchemaConfig(List.of(), List.of(),
                List.of(new SchemaConfig.CheckConstraintDefinition(CHK_AMOUNT, EXPR_AMOUNT_POSITIVE)), Map.of(),
                SchemaConfig.FullTextSearchConfig.EMPTY);

            // Act
            final String code = new EntityClassGenerator(createConfig(schema)).generate().toString();

            // Assert
            assertThat(code).contains("@CheckConstraint");
            assertThat(code).contains(CHK_AMOUNT);
            assertThat(code).contains(EXPR_AMOUNT_POSITIVE);
        }

        @Test
        void shouldEmitMultipleTableChecks() {

            // Arrange
            final SchemaConfig schema = new SchemaConfig(List.of(), List.of(),
                List.of(new SchemaConfig.CheckConstraintDefinition("", EXPR_AMOUNT_POSITIVE),
                    new SchemaConfig.CheckConstraintDefinition("", EXPR_STATUS_NOT_NULL)),
                Map.of(), SchemaConfig.FullTextSearchConfig.EMPTY);

            // Act
            final String code = new EntityClassGenerator(createConfig(schema)).generate().toString();

            // Assert
            assertThat(code).contains(EXPR_AMOUNT_POSITIVE);
            assertThat(code).contains(EXPR_STATUS_NOT_NULL);
        }
    }

    @Nested
    class EmptySchemaTests {

        @Test
        void shouldNotEmitIndexesWhenSchemaIsEmpty() {

            // Arrange

            // Act
            final String code = new EntityClassGenerator(createConfig(SchemaConfig.EMPTY)).generate().toString();

            // Assert
            assertThat(code).doesNotContain(INDEX_ANNOTATION);
            assertThat(code).doesNotContain(UNIQUE_CONSTRAINT_ANNOTATION);
        }
    }
}
