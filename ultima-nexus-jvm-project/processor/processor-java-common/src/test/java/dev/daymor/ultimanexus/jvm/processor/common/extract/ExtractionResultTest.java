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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ExtractionResult} verifying defensive
 * copying of mutable list parameters.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExtractionResultTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    @Nested
    class DefensiveCopyTests {

        @Test
        void shouldDefensivelyCopyPropertiesList() {

            // Arrange
            final List<PropertyDescriptor> mutableProps = new ArrayList<>();
            mutableProps
                .add(new PropertyDescriptor("name", TypeName.get(String.class), List.of(), false, false, false, null));

            // Act
            final ExtractionResult result = new ExtractionResult(mutableProps, List.of());
            mutableProps.clear();

            // Assert
            assertThat(result.properties()).hasSize(1);
        }

        @Test
        void shouldDefensivelyCopyEmbeddableTypesList() {

            // Arrange
            final List<EmbeddableTypeInfo> mutableTypes = new ArrayList<>();
            mutableTypes.add(new EmbeddableTypeInfo(ClassName.get(PACKAGE_NAME, "AddressEmbeddable"),
                ClassName.get(PACKAGE_NAME, "Address"), List.of(), List.of(), false, List.of(), "address",
                GetterNames.OwnerShape.BEAN));

            // Act
            final ExtractionResult result = new ExtractionResult(List.of(), mutableTypes);
            mutableTypes.clear();

            // Assert
            assertThat(result.embeddableTypes()).hasSize(1);
        }
    }
}
