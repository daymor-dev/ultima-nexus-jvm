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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceTriggerBundles;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Collects the frontend-only entities in a processing round: types carrying
 * {@code @GenerateClient} or {@code @GenerateFrontend} but no
 * {@code @GenerateStack}.
 *
 * <p>
 * These types drive the standalone-frontend (multi-repo) topology — a frontend
 * deployable that reaches a remote backend over the typed client and generates no
 * backend of its own. A type carrying {@code @GenerateStack} is handled by the full
 * stack path instead, and a type enclosed in a {@code @GenerateApplication}
 * container is left to the application processor.
 * </p>
 *
 * {@snippet :
 *
 * List<TypeElement> frontendOnly = FrontendOnlyCandidates.collect(roundEnv, elementUtils);
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendOnlyEmitter
 * @since  0.9.0
 */
final class FrontendOnlyCandidates {

    /** The annotation package. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The {@code @GenerateStack} FQN — its presence routes to the full stack path. */
    private static final String STACK_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateStack";

    /** The {@code @GenerateApplication} FQN — an enclosing one defers to the application processor. */
    private static final String APPLICATION_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateApplication";

    /** The two frontend-only triggers, in emission order. */
    private static final List<String> TRIGGERS
        = List.of(ANNOTATION_PACKAGE + ".GenerateClient", ANNOTATION_PACKAGE + ".GenerateFrontend");

    private FrontendOnlyCandidates() {

        // Not instantiable
    }

    /**
     * Collects the round's frontend-only entities, de-duplicated by qualified name
     * so a type carrying both triggers is returned once.
     *
     * @param  roundEnv     the current processing round.
     * @param  elementUtils the JSR-269 element utility used to resolve the trigger
     *                      annotation types.
     * @return              the frontend-only entities, never {@code null}.
     */
    static List<TypeElement> collect(final RoundEnvironment roundEnv, final Elements elementUtils) {

        final Map<String, TypeElement> byName = new LinkedHashMap<>();

        for (final String trigger: TRIGGERS) {

            collectFor(roundEnv, elementUtils, trigger, byName);
        }
        return List.copyOf(byName.values());
    }

    private static void collectFor(
        final RoundEnvironment roundEnv, final Elements elementUtils, final String annotationFqn,
        final Map<String, TypeElement> byName) {

        final TypeElement annotationType = elementUtils.getTypeElement(annotationFqn);

        if (annotationType == null) {

            return;
        }

        for (final TypeElement typeElement: TriggeredTypes.annotatedWith(roundEnv, elementUtils, annotationType)) {

            if (isCandidate(typeElement)) {

                byName.putIfAbsent(typeElement.getQualifiedName().toString(), typeElement);
            }
        }
    }

    private static boolean isCandidate(final TypeElement typeElement) {

        return !ElementInspector.isGenerated(new JavacSourceType(typeElement))
            && !isEnclosedInApplication(typeElement)
            && !hasAnnotation(typeElement, STACK_ANNOTATION);
    }

    private static boolean isEnclosedInApplication(final TypeElement typeElement) {

        return typeElement.getEnclosingElement() instanceof final TypeElement enclosing
            && hasAnnotation(enclosing, APPLICATION_ANNOTATION);
    }

    // Routed through the bundle walker so a type annotated @CrudApi counts as carrying the stack
    // trigger it bundles — otherwise it would be mistaken for a frontend-only candidate.
    private static boolean hasAnnotation(final TypeElement typeElement, final String annotationFqn) {

        return SourceTriggerBundles.carries(new JavacSourceType(typeElement), annotationFqn);
    }
}
