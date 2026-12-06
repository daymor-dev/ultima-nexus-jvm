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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Set;

import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.Name;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.util.Elements;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link StackProcessor} verifying processor
 * configuration and annotation processing behavior.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorTest {

    /** The annotation FQN. */
    private static final String ANNOTATION_TYPE = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The marker a generated declaration carries, as its annotation type prints it. */
    private static final String GENERATED_ANNOTATION_FQN = "javax.annotation.processing.Generated";

    /** An annotation in the same package that belongs to a different processor. */
    private static final String FOREIGN_ANNOTATION_TYPE = "dev.daymor.ultimanexus.jvm.annotation.GenerateTests";

    /** The pattern the processor declares so any bundle, wherever it is declared, invokes it. */
    private static final String ANY_ANNOTATION = "*";

    /** The application annotation FQN. */
    private static final String APPLICATION_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    @Nested
    class ProcessorConfigTests {

        @Test
        void shouldSupportEveryAnnotationWhenBundlesMayBeDeclaredAnywhere() {

            assertThat(new StackProcessor().getSupportedAnnotationTypes()).containsExactly(ANY_ANNOTATION);
        }

        @Test
        void shouldReturnDefaultIdentityMethodBuilder() {

            assertThat(new StackProcessor().identityMethodBuilder()).isInstanceOf(DefaultIdentityMethodBuilder.class);
        }
    }

    @Nested
    class EarlyExitTests {

        @Test
        void shouldClaimNothingWhenAnnotationTypeNotFound() {

            // Arrange
            final Elements elements = mockElements();
            final StackProcessor processor = initProcessor(elements);
            given(elements.getTypeElement(ANNOTATION_TYPE)).willReturn(null);

            // Act
            final boolean result = processor.process(Set.of(), mock(RoundEnvironment.class));

            // Assert
            assertThat(result).isFalse();
        }

        @Test
        void shouldNotClaimAnnotationsOwnedByAnotherProcessor() {

            // Arrange
            final Elements elements = mockElements();
            final StackProcessor processor = initProcessor(elements);
            final TypeElement annotationType = mockTrigger();
            given(elements.getTypeElement(ANNOTATION_TYPE)).willReturn(annotationType);
            final RoundEnvironment roundEnv = mock(RoundEnvironment.class);
            doReturn(Set.of()).when(roundEnv).getElementsAnnotatedWith(annotationType);

            // Act — the round also offers an annotation this processor does not own
            final boolean result = processor.process(Set.of(annotationType, mockForeignAnnotation()), roundEnv);

            // Assert — claiming it would starve its own processor
            assertThat(result).isFalse();
        }

        @Test
        void shouldSkipNonTypeElements() {

            // Arrange
            final Elements elements = mockElements();
            final StackProcessor processor = initProcessor(elements);
            final TypeElement annotationType = mockTrigger();
            given(elements.getTypeElement(ANNOTATION_TYPE)).willReturn(annotationType);
            final RoundEnvironment roundEnv = mock(RoundEnvironment.class);
            final Element nonTypeElement = mock(Element.class);
            doReturn(Set.of(nonTypeElement)).when(roundEnv).getElementsAnnotatedWith(annotationType);

            // Act
            final boolean result = processor.process(Set.of(annotationType), roundEnv);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldSkipGeneratedTypes() {

            // Arrange
            final Elements elements = mockElements();
            final StackProcessor processor = initProcessor(elements);
            final TypeElement annotationType = mockTrigger();
            given(elements.getTypeElement(ANNOTATION_TYPE)).willReturn(annotationType);

            final TypeElement typeElement = mock(TypeElement.class);
            final RoundEnvironment roundEnv = mock(RoundEnvironment.class);
            doReturn(Set.of(typeElement)).when(roundEnv).getElementsAnnotatedWith(annotationType);

            // The neutral declaration reports an annotation by the qualified name its type prints,
            // so that is what a fixture standing in for generated output has to answer.
            final AnnotationMirror generatedMirror = mock(AnnotationMirror.class);
            final DeclaredType generatedDeclaredType = mock(DeclaredType.class, GENERATED_ANNOTATION_FQN);
            given(generatedMirror.getAnnotationType()).willReturn(generatedDeclaredType);
            doReturn(List.of(generatedMirror)).when(typeElement).getAnnotationMirrors();

            // Act
            final boolean result = processor.process(Set.of(annotationType), roundEnv);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldSkipTypesEnclosedInGenerateApplication() {

            // Arrange
            final Elements elements = mockElements();
            final StackProcessor processor = initProcessor(elements);
            final TypeElement annotationType = mockTrigger();
            given(elements.getTypeElement(ANNOTATION_TYPE)).willReturn(annotationType);

            final TypeElement typeElement = mock(TypeElement.class);
            final RoundEnvironment roundEnv = mock(RoundEnvironment.class);
            doReturn(Set.of(typeElement)).when(roundEnv).getElementsAnnotatedWith(annotationType);

            // Not generated
            ElementMocks.stubLeafAnnotations(typeElement);

            // Enclosed in @GenerateApplication class
            final TypeElement enclosingType = mock(TypeElement.class);
            given(typeElement.getEnclosingElement()).willReturn(enclosingType);

            final AnnotationMirror appMirror = mock(AnnotationMirror.class);
            final DeclaredType appDeclaredType = mock(DeclaredType.class);
            given(appMirror.getAnnotationType()).willReturn(appDeclaredType);
            given(appDeclaredType.toString()).willReturn(APPLICATION_ANNOTATION);
            doReturn(List.of(appMirror)).when(enclosingType).getAnnotationMirrors();

            // Act
            final boolean result = processor.process(Set.of(annotationType), roundEnv);

            // Assert
            assertThat(result).isTrue();
        }

        private static Elements mockElements() {

            return mock(Elements.class);
        }

        private static TypeElement mockTrigger() {

            final TypeElement trigger = mock(TypeElement.class);
            final Name qualifiedName = mock(Name.class);
            given(qualifiedName.toString()).willReturn(ANNOTATION_TYPE);
            given(trigger.getQualifiedName()).willReturn(qualifiedName);
            return trigger;
        }

        private static TypeElement mockForeignAnnotation() {

            final TypeElement foreign = mock(TypeElement.class);
            final Name qualifiedName = mock(Name.class);
            given(qualifiedName.toString()).willReturn(FOREIGN_ANNOTATION_TYPE);
            given(foreign.getQualifiedName()).willReturn(qualifiedName);
            return foreign;
        }

        private static StackProcessor initProcessor(final Elements elements) {

            final ProcessingEnvironment env = mock(ProcessingEnvironment.class);
            final Messager messager = mock(Messager.class);
            given(env.getElementUtils()).willReturn(elements);
            given(env.getMessager()).willReturn(messager);
            final StackProcessor processor = new StackProcessor();
            processor.init(env);
            return processor;
        }
    }
}
