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

import javax.lang.model.SourceVersion;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterProcessor} verifying annotation
 * name, layer suffix, and supported source version.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterProcessorTest {

    /** The processor under test. */
    private final InputAdapterProcessor processor = new InputAdapterProcessor();

    @Nested
    class ProcessorConfigTests {

        @Test
        void shouldReturnCorrectAnnotationSimpleName() {

            assertThat(processor.annotationSimpleName()).isEqualTo("GenerateInputAdapter");
        }

        @Test
        void shouldReturnCorrectLayerSuffix() {

            assertThat(processor.layerSuffix()).isEqualTo("InputAdapter");
        }

        @Test
        void shouldSupportJava25() {

            assertThat(processor.getSupportedSourceVersion()).isEqualTo(SourceVersion.RELEASE_25);
        }

        @Test
        void shouldSupportEveryAnnotationWhenBundlesMayBeDeclaredAnywhere() {

            assertThat(processor.getSupportedAnnotationTypes()).containsExactly("*");
        }
    }
}
