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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CompositeKeyClassGenerator} verifying
 * the generated {@code @Embeddable} composite key class.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CompositeKeyClassGeneratorTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "TenantCompany";

    /** Test processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The String type. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The UUID type. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The tenant field name. */
    private static final String TENANT_FIELD = "tenantId";

    /** The company field name. */
    private static final String COMPANY_FIELD = "companyId";

    /** {@code @Embeddable} literal reused across assertions. */
    private static final String EMBEDDABLE_LITERAL = "@Embeddable";

    /** {@code implements Serializable} literal reused across assertions. */
    private static final String SERIALIZABLE_LITERAL = "implements Serializable";

    /** {@code equals(Object obj)} literal reused across assertions. */
    private static final String EQUALS_LITERAL = "equals(Object obj)";

    /** Column-name override literal reused across assertions. */
    private static final String COMPANY_ID_COLUMN_LITERAL = "name = \"company_id\"";

    private List<CompositeKeyClassGenerator.KeyComponent> twoComponents() {

        return List.of(new CompositeKeyClassGenerator.KeyComponent(TENANT_FIELD, STRING_TYPE),
            new CompositeKeyClassGenerator.KeyComponent(COMPANY_FIELD, UUID_TYPE));
    }

    private CompositeKeyClassGenerator createGenerator() {

        return new CompositeKeyClassGenerator(PACKAGE_NAME, ENTITY_NAME, twoComponents(), PROCESSOR_NAME);
    }

    @Nested
    class ClassStructureTests {

        @Test
        void shouldGenerateEmbeddableAnnotation() {

            // Arrange & Act
            final JavaFile file = createGenerator().generate();

            // Assert
            assertThat(file.toString()).contains(EMBEDDABLE_LITERAL);
        }

        @Test
        void shouldImplementSerializable() {

            // Arrange & Act
            final JavaFile file = createGenerator().generate();

            // Assert
            assertThat(file.toString()).contains(SERIALIZABLE_LITERAL);
        }

        @Test
        void shouldAddGeneratedAnnotation() {

            // Arrange & Act
            final JavaFile file = createGenerator().generate();

            // Assert
            assertThat(file.toString()).contains("@Generated");
        }

        @Test
        void shouldNameClassEntityNamePlusId() {

            // Arrange & Act
            final JavaFile file = createGenerator().generate();

            // Assert
            assertThat(file.toString()).contains("class TenantCompanyId");
        }
    }

    @Nested
    class FieldTests {

        @Test
        void shouldGenerateColumnAnnotationsWithSnakeCase() {

            // Arrange & Act
            final String code = createGenerator().generate().toString();

            // Assert
            assertThat(code).contains("name = \"tenant_id\"");
            assertThat(code).contains(COMPANY_ID_COLUMN_LITERAL);
        }

        @Test
        void shouldGenerateNonNullableColumns() {

            // Arrange & Act
            final String code = createGenerator().generate().toString();

            // Assert
            assertThat(code).contains("nullable = false");
        }

        @Test
        void shouldGenerateCorrectFieldTypes() {

            // Arrange & Act
            final String code = createGenerator().generate().toString();

            // Assert
            assertThat(code).contains("String tenantId");
            assertThat(code).contains("UUID companyId");
        }
    }

    @Nested
    class MethodTests {

        @Test
        void shouldGenerateNoArgConstructor() {

            // Arrange & Act
            final String code = createGenerator().generate().toString();

            // Assert
            assertThat(code).contains("TenantCompanyId()");
        }

        @Test
        void shouldGenerateAllArgsConstructor() {

            // Arrange & Act
            final String code = createGenerator().generate().toString();

            // Assert
            assertThat(code).contains("TenantCompanyId(String tenantId, UUID companyId)");
        }

        @Test
        void shouldGenerateGetters() {

            // Arrange & Act
            final String code = createGenerator().generate().toString();

            // Assert
            assertThat(code).contains("getTenantId()");
            assertThat(code).contains("getCompanyId()");
        }

        @Test
        void shouldGenerateEqualsMethod() {

            // Arrange & Act
            final String code = createGenerator().generate().toString();

            // Assert
            assertThat(code).contains(EQUALS_LITERAL);
            assertThat(code).contains("instanceof");
        }

        @Test
        void shouldGenerateHashCodeMethod() {

            // Arrange & Act
            final String code = createGenerator().generate().toString();

            // Assert
            assertThat(code).contains("hashCode()");
            assertThat(code).contains("Objects.hash");
        }
    }

    @Nested
    class KeyClassNameTests {

        @Test
        void shouldReturnCorrectKeyClassName() {

            // Arrange
            final CompositeKeyClassGenerator gen = createGenerator();

            // Act
            final ClassName keyName = gen.keyClassName();

            // Assert
            assertThat(keyName.simpleName()).isEqualTo("TenantCompanyId");
            assertThat(keyName.packageName()).isEqualTo(PACKAGE_NAME);
        }
    }
}
