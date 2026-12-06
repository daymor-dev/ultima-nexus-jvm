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

import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StronglyTypedIdRecordGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StronglyTypedIdRecordGeneratorTest {

    /** Test package. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test record name. */
    private static final String RECORD_NAME = "CompanyId";

    /** Test component name. */
    private static final String COMPONENT_NAME = "value";

    /** Test processor canonical name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    private StronglyTypedIdRecordGenerator createGenerator() {

        return new StronglyTypedIdRecordGenerator(PACKAGE_NAME, RECORD_NAME, COMPONENT_NAME, TypeName.get(UUID.class),
            PROCESSOR_NAME);
    }

    @Test
    void shouldGeneratePackageDeclaration() {

        // Arrange & Act
        final String source = createGenerator().generate();

        // Assert
        assertThat(source).contains("package com.example;");
    }

    @Test
    void shouldGenerateRecordDeclarationWithComponent() {

        // Arrange & Act
        final String source = createGenerator().generate();

        // Assert
        assertThat(source).contains("public record CompanyId(java.util.UUID value) {}");
    }

    @Test
    void shouldEmitGeneratedAnnotation() {

        // Arrange & Act
        final String source = createGenerator().generate();

        // Assert
        assertThat(source).contains("@Generated(\"test.Processor\")");
    }

    @Test
    void shouldExposeRecordClassName() {

        // Arrange & Act
        final ClassName name = createGenerator().recordClassName();

        // Assert
        assertThat(name.packageName()).isEqualTo(PACKAGE_NAME);
        assertThat(name.simpleName()).isEqualTo(RECORD_NAME);
    }

    @Test
    void shouldExposeQualifiedName() {

        // Arrange & Act
        final String qn = createGenerator().qualifiedName();

        // Assert
        assertThat(qn).isEqualTo("com.example.CompanyId");
    }
}
