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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CustomDependencySupport} verifying field
 * generation, constructor parameter injection, and getter method
 * creation for custom dependencies.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CustomDependencySupportTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test class name for generated TypeSpec. */
    private static final String TEST_CLASS = "TestClass";

    /** Search service field name. */
    private static final String SEARCH_FIELD = "searchService";

    /** Search service getter name. */
    private static final String SEARCH_GETTER = "getSearchService";

    /** Audit service field name. */
    private static final String AUDIT_FIELD = "auditService";

    /** Audit service getter name. */
    private static final String AUDIT_GETTER = "getAuditService";

    /** Output port field name (existing framework field). */
    private static final String OUTPUT_PORT_FIELD = "outputPort";

    /** Search service type for tests. */
    private static final ClassName SEARCH_SERVICE_TYPE = ClassName.get(PACKAGE_NAME, "SearchService");

    /** Audit service type for tests. */
    private static final ClassName AUDIT_SERVICE_TYPE = ClassName.get(PACKAGE_NAME, "AuditService");

    /** Expected field declaration for search service. */
    private static final String SEARCH_FIELD_DECL = "private final com.example.SearchService searchService";

    /** Expected field declaration for audit service. */
    private static final String AUDIT_FIELD_DECL = "private final com.example.AuditService auditService";

    private static EntityMetadata metadataWithDeps(final List<CustomDependency> deps) {

        return GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(), "CompanyService", deps);
    }

    @Nested
    class AddCustomDependenciesTests {

        @Test
        void shouldAddFieldForCustomDependency() {

            // Arrange
            final TypeSpec.Builder classBuilder = TypeSpec.classBuilder(TEST_CLASS);
            final MethodSpec.Builder ctorBuilder = MethodSpec.constructorBuilder();
            final EntityMetadata metadata
                = metadataWithDeps(List.of(new CustomDependency(SEARCH_SERVICE_TYPE, SEARCH_FIELD, SEARCH_GETTER)));

            // Act
            CustomDependencySupport.addCustomDependencies(classBuilder, ctorBuilder, metadata, OUTPUT_PORT_FIELD);

            // Assert
            assertThat(classBuilder.build().toString()).contains(SEARCH_FIELD_DECL);
        }

        @Test
        void shouldAddConstructorParameter() {

            // Arrange
            final TypeSpec.Builder classBuilder = TypeSpec.classBuilder(TEST_CLASS);
            final MethodSpec.Builder ctorBuilder = MethodSpec.constructorBuilder();
            final EntityMetadata metadata
                = metadataWithDeps(List.of(new CustomDependency(SEARCH_SERVICE_TYPE, SEARCH_FIELD, SEARCH_GETTER)));

            // Act
            CustomDependencySupport.addCustomDependencies(classBuilder, ctorBuilder, metadata, OUTPUT_PORT_FIELD);

            // Assert
            final String code = ctorBuilder.build().toString();
            assertThat(code).contains("this.searchService = searchService");
        }

        @Test
        void shouldAddGetterOverride() {

            // Arrange
            final TypeSpec.Builder classBuilder = TypeSpec.classBuilder(TEST_CLASS);
            final MethodSpec.Builder ctorBuilder = MethodSpec.constructorBuilder();
            final EntityMetadata metadata
                = metadataWithDeps(List.of(new CustomDependency(SEARCH_SERVICE_TYPE, SEARCH_FIELD, SEARCH_GETTER)));

            // Act
            CustomDependencySupport.addCustomDependencies(classBuilder, ctorBuilder, metadata, OUTPUT_PORT_FIELD);

            // Assert
            final String code = classBuilder.build().toString();
            assertThat(code).contains("@java.lang.Override");
            assertThat(code).contains(SEARCH_GETTER + "()");
        }

        @Test
        void shouldSkipFieldWhenNameMatchesExistingField() {

            // Arrange
            final TypeSpec.Builder classBuilder = TypeSpec.classBuilder(TEST_CLASS);
            final MethodSpec.Builder ctorBuilder = MethodSpec.constructorBuilder();
            final EntityMetadata metadata = metadataWithDeps(
                List.of(new CustomDependency(SEARCH_SERVICE_TYPE, OUTPUT_PORT_FIELD, "getOutputPort")));

            // Act
            CustomDependencySupport.addCustomDependencies(classBuilder, ctorBuilder, metadata, OUTPUT_PORT_FIELD);

            // Assert
            final String code = classBuilder.build().toString();
            assertThat(code).doesNotContain("private final com.example.SearchService outputPort");
            assertThat(code).contains("getOutputPort()");
        }

        @Test
        void shouldHandleMultipleCustomDependencies() {

            // Arrange
            final TypeSpec.Builder classBuilder = TypeSpec.classBuilder(TEST_CLASS);
            final MethodSpec.Builder ctorBuilder = MethodSpec.constructorBuilder();
            final EntityMetadata metadata
                = metadataWithDeps(List.of(new CustomDependency(SEARCH_SERVICE_TYPE, SEARCH_FIELD, SEARCH_GETTER),
                    new CustomDependency(AUDIT_SERVICE_TYPE, AUDIT_FIELD, AUDIT_GETTER)));

            // Act
            CustomDependencySupport.addCustomDependencies(classBuilder, ctorBuilder, metadata, OUTPUT_PORT_FIELD);

            // Assert
            final String code = classBuilder.build().toString();
            assertThat(code).contains(SEARCH_FIELD_DECL);
            assertThat(code).contains(AUDIT_FIELD_DECL);
            assertThat(code).contains(SEARCH_GETTER + "()");
            assertThat(code).contains(AUDIT_GETTER + "()");
        }

        @Test
        void shouldDoNothingWhenNoDependencies() {

            // Arrange
            final TypeSpec.Builder classBuilder = TypeSpec.classBuilder(TEST_CLASS);
            final MethodSpec.Builder ctorBuilder = MethodSpec.constructorBuilder();
            final EntityMetadata metadata = metadataWithDeps(List.of());

            // Act
            CustomDependencySupport.addCustomDependencies(classBuilder, ctorBuilder, metadata, OUTPUT_PORT_FIELD);

            // Assert
            final TypeSpec built = classBuilder.build();
            assertThat(built.fieldSpecs).isEmpty();
            assertThat(built.methodSpecs).isEmpty();
        }
    }
}
