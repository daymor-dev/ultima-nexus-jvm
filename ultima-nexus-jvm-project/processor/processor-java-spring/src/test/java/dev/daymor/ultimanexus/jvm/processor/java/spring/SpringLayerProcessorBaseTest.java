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

import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link AbstractSpringLayerProcessor} verifying
 * shared processing logic through {@link ControllerProcessor} as
 * the concrete test subject.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringLayerProcessorBaseTest {

    /** The annotation FQN. */
    private static final String ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateController";

    /** The Generated annotation simple name. */
    private static final String GENERATED_SIMPLE_NAME = "Generated";

    private static TypeElement mockTrigger() {

        final TypeElement trigger = mock(TypeElement.class);
        final Name qualifiedName = mock(Name.class);
        given(qualifiedName.toString()).willReturn(ANNOTATION_FQN);
        given(trigger.getQualifiedName()).willReturn(qualifiedName);
        return trigger;
    }

    @Nested
    class EarlyExitTests {

        @Test
        void shouldClaimNothingWhenAnnotationTypeNotFound() {

            // Arrange
            final Elements elements = mock(Elements.class);
            final ControllerProcessor processor = initProcessor(elements);
            given(elements.getTypeElement(ANNOTATION_FQN)).willReturn(null);

            // Act
            final boolean result = processor.process(Set.of(), mock(RoundEnvironment.class));

            // Assert
            assertThat(result).isFalse();
        }

        @Test
        void shouldSkipNonTypeElements() {

            // Arrange
            final Elements elements = mock(Elements.class);
            final ControllerProcessor processor = initProcessor(elements);
            final TypeElement annotationType = mockTrigger();
            given(elements.getTypeElement(ANNOTATION_FQN)).willReturn(annotationType);
            final RoundEnvironment roundEnv = mock(RoundEnvironment.class);
            final Element nonTypeElement = mock(Element.class);
            doReturn(Set.of(nonTypeElement)).when(roundEnv).getElementsAnnotatedWith(annotationType);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
        }

        @Test
        void shouldSkipGeneratedTypes() {

            // Arrange
            final Elements elements = mock(Elements.class);
            final ControllerProcessor processor = initProcessor(elements);
            final TypeElement annotationType = mockTrigger();
            given(elements.getTypeElement(ANNOTATION_FQN)).willReturn(annotationType);
            final RoundEnvironment roundEnv = mock(RoundEnvironment.class);
            final TypeElement typeElement = mock(TypeElement.class);
            doReturn(Set.of(typeElement)).when(roundEnv).getElementsAnnotatedWith(annotationType);

            // Stub isGenerated: asElement().getSimpleName()
            final AnnotationMirror generatedMirror = mock(AnnotationMirror.class);
            final DeclaredType generatedDeclaredType = mock(DeclaredType.class);
            final TypeElement generatedElement = mock(TypeElement.class);
            given(generatedMirror.getAnnotationType()).willReturn(generatedDeclaredType);
            given(generatedDeclaredType.asElement()).willReturn(generatedElement);
            final Name generatedName = ElementMocks.mockName(GENERATED_SIMPLE_NAME);
            given(generatedElement.getSimpleName()).willReturn(generatedName);
            doReturn(List.of(generatedMirror)).when(typeElement).getAnnotationMirrors();

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
        }

        private static ControllerProcessor initProcessor(final Elements elements) {

            final ProcessingEnvironment env = mock(ProcessingEnvironment.class);
            final Messager messager = mock(Messager.class);
            given(env.getElementUtils()).willReturn(elements);
            given(env.getMessager()).willReturn(messager);
            final ControllerProcessor processor = new ControllerProcessor();
            processor.init(env);
            return processor;
        }
    }
}
