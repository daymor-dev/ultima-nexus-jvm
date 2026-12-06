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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

/**
 * Finds the types a generation trigger applies to in a processing round.
 *
 * <p>
 * A trigger reaches a type either written on it directly, or carried by a
 * bundling annotation such as {@code @CrudApi}, which exists so one annotation
 * declares a whole stack. Asking the compiler for the types annotated with the
 * trigger finds only the first: a bundling annotation shipped in a jar is not
 * part of the round, so the trigger it carries is invisible there and the types
 * using it would never be generated.
 * </p>
 *
 * <p>
 * The bundles are therefore found among the annotations written on the round's
 * types and scanned directly — the framework's own bundles and any bundle an
 * application declares in its own package alike. Every attribute reader
 * resolves a bundled trigger through its meta-annotations, so a bundle's
 * configuration is readable wherever the bundle is declared.
 * </p>
 *
 * <p>
 * A processor using this discovery declares {@link #ANY_ANNOTATION} as its
 * supported annotation type: the compiler invokes a processor only for the
 * annotations it names, and a type using an application's bundle carries none
 * of the framework's. Such a processor must not claim the annotations it is
 * offered, since it is offered every annotation of the round, including those
 * other processors are waiting to see.
 * </p>
 *
 * {@snippet :
 *
 * for (TypeElement entity: TriggeredTypes.annotatedWith(roundEnv, elements, generateStack)) {
 *
 *     generateStackFor(entity);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class TriggeredTypes {

    /**
     * The supported-annotation pattern of a processor that discovers its
     * triggers through bundles.
     *
     * {@snippet :
     *
     * @Override
     * public Set<String> getSupportedAnnotationTypes() {
     *
     *     return Set.of(TriggeredTypes.ANY_ANNOTATION);
     * }
     * }
     */
    public static final String ANY_ANNOTATION = "*";

    private TriggeredTypes() {

        // Not instantiable
    }

    /**
     * Returns every type the trigger applies to, directly or through a bundling
     * annotation, whichever package declares it.
     *
     * <p>
     * Annotation declarations are never returned: a bundle carries the trigger
     * so that the types using it are generated, and is not itself a generation
     * target.
     * </p>
     *
     * @param  roundEnv the current processing round
     * @param  elements the element utilities used to read the round's annotations
     * @param  trigger  the trigger annotation to resolve
     * @return          the triggered types, without duplicates
     */
    public static List<TypeElement> annotatedWith(
        final RoundEnvironment roundEnv, final Elements elements, final TypeElement trigger) {

        final Set<TypeElement> triggered = new LinkedHashSet<>();
        collectDirect(roundEnv, trigger, triggered);

        for (final TypeElement bundle: TriggerBundles.usedIn(roundEnv, elements,
            trigger.getQualifiedName().toString())) {

            collectDirect(roundEnv, bundle, triggered);
        }
        return List.copyOf(triggered);
    }

    /**
     * Returns the declarations a trigger was written on that are not types.
     *
     * <p>
     * A trigger targeting only types cannot reach one, so this is normally
     * empty; a processor uses it to report the mistake against the exact
     * declaration rather than failing silently.
     * </p>
     *
     * @param  roundEnv the current processing round
     * @param  trigger  the trigger annotation to inspect
     * @return          the non-type declarations carrying the trigger
     */
    public static List<Element> nonTypeTargets(final RoundEnvironment roundEnv, final TypeElement trigger) {

        return roundEnv.getElementsAnnotatedWith(trigger)
            .stream()
            .filter(annotated -> !(annotated instanceof TypeElement))
            .map(Element.class::cast)
            .toList();
    }

    /**
     * Returns the annotation interfaces declared in the round, nested ones
     * included.
     *
     * <p>
     * These are the bundles the round's own sources declare; a processor
     * inspects them to reject a declaration whose composition would not
     * survive into its class file.
     * </p>
     *
     * {@snippet :
     *
     * BundleRetention.report(JavacSourceType.wrapAll(TriggeredTypes.annotationDeclarations(roundEnv)), environment);
     * }
     *
     * @param  roundEnv the current processing round
     * @return          the declared annotation interfaces, outermost first
     */
    public static List<TypeElement> annotationDeclarations(final RoundEnvironment roundEnv) {

        final List<TypeElement> declarations = new ArrayList<>();
        final Deque<Element> pending = new ArrayDeque<>(roundEnv.getRootElements());

        while (!pending.isEmpty()) {

            if (pending.pop() instanceof final TypeElement type) {

                if (type.getKind() == ElementKind.ANNOTATION_TYPE) {

                    declarations.add(type);
                }
                pending.addAll(type.getEnclosedElements());
            }
        }
        return List.copyOf(declarations);
    }

    private static void collectDirect(
        final RoundEnvironment roundEnv, final TypeElement annotation, final Set<TypeElement> triggered) {

        for (final Element annotated: roundEnv.getElementsAnnotatedWith(annotation)) {

            if (annotated instanceof final TypeElement typeElement
                && typeElement.getKind() != ElementKind.ANNOTATION_TYPE) {

                triggered.add(typeElement);
            }
        }
    }
}
