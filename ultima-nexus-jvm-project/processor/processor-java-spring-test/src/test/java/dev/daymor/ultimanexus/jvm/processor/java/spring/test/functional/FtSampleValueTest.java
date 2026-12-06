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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FtSampleValue} covering the request-body value of a
 * required enum field.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FtSampleValueTest {

    /** The enum-typed field. */
    private static final String STATUS = "status";

    /** An enum-typed property. */
    private static final PropertyDescriptor STATUS_PROPERTY = new PropertyDescriptor(STATUS,
        ClassName.get("com.example", "OrderStatus"), List.<AnnotationSpec>of(), true, false, false, null);

    @Test
    void shouldSendFirstDeclaredConstantWhenEnumConstantsAreKnown() {

        // Arrange
        final PropertyCatalog catalog
            = new PropertyCatalog(List.of(STATUS_PROPERTY), List.of(), Map.of(STATUS, List.of("DRAFT", "SUBMITTED")));

        // Act
        final String value = FtSampleValue.jsonValue(STATUS_PROPERTY, catalog);

        // Assert
        assertThat(value).isEqualTo("\"DRAFT\"");
    }

    @Test
    void shouldOmitEnumWhenItsConstantsAreUnknown() {

        // Arrange
        final PropertyCatalog catalog = new PropertyCatalog(List.of(STATUS_PROPERTY), List.of());

        // Act
        final String value = FtSampleValue.jsonValue(STATUS_PROPERTY, catalog);

        // Assert
        assertThat(value).isNull();
    }
}
