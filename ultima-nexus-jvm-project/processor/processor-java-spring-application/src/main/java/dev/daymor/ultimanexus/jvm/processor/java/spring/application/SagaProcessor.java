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

import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Annotation processor for {@code @Saga}.
 *
 * <p>
 * Emits the saga definition assembling the annotated class's
 * {@code @SagaStep} methods into an ordered, compensating transaction.
 * The steps are read vendor-neutrally by {@link SagaStepReader} and
 * emitted by {@link SagaDefinitionGenerator}, so the user's methods stay
 * ordinary methods and the framework supplies only the orchestration.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SagaStepReader
 * @since  0.9.0
 */
@SupportedAnnotationTypes(SagaStepReader.SAGA_FQN)
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class SagaProcessor extends AbstractProcessor {

    @Override
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        final @Nullable TypeElement sagaAnnotation
            = processingEnv.getElementUtils().getTypeElement(SagaStepReader.SAGA_FQN);

        if (sagaAnnotation == null) {

            return false;
        }
        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);

        for (final Element element: roundEnv.getElementsAnnotatedWith(sagaAnnotation)) {

            if (element.getKind() == ElementKind.CLASS && element instanceof final TypeElement sagaType) {

                SagaEmitter.emit(new JavacSourceType(sagaType), environment);
            }
        }
        return true;
    }
}
