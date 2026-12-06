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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.Map;
import java.util.Set;

import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.Name;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.featureflag.DeclaredFlags;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link ApplicationProcessor} verifying processor
 * configuration and annotation processing behavior.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationProcessorTest {

    /** The annotation FQN. */
    private static final String ANNOTATION_TYPE = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    private static TypeElement mockTrigger() {

        final TypeElement trigger = mock(TypeElement.class);
        final Name qualifiedName = mock(Name.class);
        given(qualifiedName.toString()).willReturn(ANNOTATION_TYPE);
        given(trigger.getQualifiedName()).willReturn(qualifiedName);
        return trigger;
    }

    @Nested
    class ProcessorConfigTests {

        @Test
        void shouldSupportEveryAnnotationWhenBundlesMayBeDeclaredAnywhere() {

            assertThat(new ApplicationProcessor().getSupportedAnnotationTypes()).containsExactly("*");
        }

        @Test
        void shouldSupportTheDeclaredFlagsOptionWhenTheEmitterValidatesFeatureFlags() {

            assertThat(new ApplicationProcessor().getSupportedOptions()).contains(DeclaredFlags.OPTION);
        }

        @Test
        void shouldReturnDefaultIdentityMethodBuilder() {

            final ApplicationEmitter emitter = new ApplicationEmitter(ApplicationProcessor.class.getCanonicalName(),
                EntityGenerationExtensions.empty(), MigrationRegistrar.forOptions(Map.of()));

            assertThat(emitter.identityMethodBuilder()).isInstanceOf(DefaultIdentityMethodBuilder.class);
        }
    }

    @Nested
    class EarlyExitTests {

        @Test
        void shouldClaimNothingWhenAnnotationTypeNotFound() {

            // Arrange
            final ProcessingEnvironment env = mock(ProcessingEnvironment.class);
            final Elements elements = mock(Elements.class);
            final Messager messager = mock(Messager.class);
            given(env.getElementUtils()).willReturn(elements);
            given(env.getMessager()).willReturn(messager);
            final ApplicationProcessor processor = new ApplicationProcessor();
            processor.init(env);
            given(elements.getTypeElement(ANNOTATION_TYPE)).willReturn(null);

            // Act
            final boolean result = processor.process(Set.of(), mock(RoundEnvironment.class));

            // Assert
            assertThat(result).isFalse();
        }

        @Test
        void shouldSkipNonTypeElements() {

            // Arrange
            final ProcessingEnvironment env = mock(ProcessingEnvironment.class);
            final Elements elements = mock(Elements.class);
            final Messager messager = mock(Messager.class);
            final RoundEnvironment roundEnv = mock(RoundEnvironment.class);
            given(env.getElementUtils()).willReturn(elements);
            given(env.getMessager()).willReturn(messager);
            final ApplicationProcessor processor = new ApplicationProcessor();
            processor.init(env);

            final TypeElement annotationType = mockTrigger();
            given(elements.getTypeElement(ANNOTATION_TYPE)).willReturn(annotationType);
            final Element nonTypeElement = mock(Element.class);
            doReturn(Set.of(nonTypeElement)).when(roundEnv).getElementsAnnotatedWith(annotationType);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
        }
    }
}
