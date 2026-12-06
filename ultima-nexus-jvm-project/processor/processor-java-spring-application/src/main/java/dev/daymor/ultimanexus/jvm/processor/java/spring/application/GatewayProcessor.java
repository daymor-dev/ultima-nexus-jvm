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

import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Annotation processor for {@code @GenerateGateway}.
 *
 * <p>
 * Emits the route locator that turns the annotated application into an API
 * gateway, forwarding each declared path prefix to a logical backend
 * service. The routes are read vendor-neutrally by
 * {@link GatewayRouteReader} and emitted by {@link GatewayRouteGenerator}.
 * </p>
 *
 * <p>
 * A gateway application routes rather than serving its own entities, so
 * combining {@code @GenerateGateway} with {@code @GenerateApplication} on
 * one class is rejected. The two generate incompatible applications — one a
 * reactive proxy, the other a service with its own persistence — and
 * emitting both would produce an application that is half of each.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GatewayRouteReader
 * @since  0.9.0
 */
@SupportedAnnotationTypes(GatewayRouteReader.GENERATE_GATEWAY_FQN)
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class GatewayProcessor extends AbstractProcessor {

    @Override
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);

        for (final Element element: roundEnv.getElementsAnnotatedWith(
            processingEnv.getElementUtils().getTypeElement(GatewayRouteReader.GENERATE_GATEWAY_FQN))) {

            if (element.getKind() == ElementKind.CLASS && element instanceof final TypeElement applicationType) {

                GatewayEmitter.emit(new JavacSourceType(applicationType), environment);
            }
        }
        return true;
    }
}
