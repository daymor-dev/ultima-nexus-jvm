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
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

import dev.daymor.ultimanexus.jvm.processor.source.MetaAnnotationScope;

/**
 * Finds the bundling annotations that carry a given generation trigger in a
 * processing round.
 *
 * <p>
 * A bundling annotation exists so an entity declares one annotation instead of
 * several: {@code @CrudApi} carries {@code @GenerateStack} together with the
 * query and persistence configuration a typical stack wants. An application may
 * declare its own bundle in its own package the same way —
 * {@code @TeamCrud} meta-annotated with {@code @GenerateStack} and
 * {@code @Secured} — so the bundles are found where they are used: every
 * annotation written on a type of the round is checked for the trigger among
 * its meta-annotations, transitively. There is no registry to keep current and
 * no package a bundle has to live in.
 * </p>
 *
 * {@snippet :
 *
 * Set<TypeElement> bundles = TriggerBundles.usedIn(roundEnv, elements, STACK_ANNOTATION);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class TriggerBundles {

    private TriggerBundles() {

        // Not instantiable
    }

    /**
     * Returns the bundling annotations written on the round's types that carry
     * the given trigger.
     *
     * <p>
     * Nested types are inspected as well as top-level ones, and inherited
     * annotations count, matching what the compiler reports as annotated. The
     * meta-annotation walk is transitive, so a bundle composed of another
     * bundle is reported too, and cycles are tolerated.
     * </p>
     *
     * {@snippet :
     *
     * // @TeamCrud record Widget(...) {} with @GenerateStack @interface TeamCrud {}
     * TriggerBundles.usedIn(roundEnv, elements, STACK_ANNOTATION); // [TeamCrud]
     * }
     *
     * @param  roundEnv   the current processing round
     * @param  elements   the element utilities used to read inherited annotations
     * @param  triggerFqn the fully qualified name of the trigger annotation
     * @return            the bundling annotations, in first-use order, never
     *                    {@code null}
     */
    public static
        Set<TypeElement> usedIn(final RoundEnvironment roundEnv, final Elements elements, final String triggerFqn) {

        final Map<String, Boolean> verdicts = new HashMap<>();
        final Set<TypeElement> bundles = new LinkedHashSet<>();
        final Deque<Element> pending = new ArrayDeque<>(roundEnv.getRootElements());

        while (!pending.isEmpty()) {

            final Element element = pending.pop();

            if (element instanceof final TypeElement type) {

                collectBundles(elements.getAllAnnotationMirrors(type), triggerFqn, verdicts, bundles);
                pending.addAll(type.getEnclosedElements());
            }
        }
        return Collections.unmodifiableSet(bundles);
    }

    private static void collectBundles(
        final Iterable<? extends AnnotationMirror> mirrors, final String triggerFqn,
        final Map<String, Boolean> verdicts, final Set<TypeElement> bundles) {

        for (final AnnotationMirror mirror: mirrors) {

            if (mirror.getAnnotationType().asElement() instanceof final TypeElement annotation
                && verdicts.computeIfAbsent(annotation.getQualifiedName().toString(),
                    name -> isBundle(annotation, name, triggerFqn))) {

                bundles.add(annotation);
            }
        }
    }

    private static boolean isBundle(final TypeElement annotation, final String name, final String triggerFqn) {

        return !triggerFqn.equals(name)
            && MetaAnnotationScope.composes(name)
            && carriesTrigger(annotation, triggerFqn, new HashSet<>());
    }

    private static
        boolean carriesTrigger(final TypeElement annotation, final String triggerFqn, final Set<String> visited) {

        return visited.add(annotation.getQualifiedName().toString())
            && annotation.getAnnotationMirrors()
                .stream()
                .anyMatch(mirror -> matchesOrCarries(mirror, triggerFqn, visited));
    }

    private static
        boolean matchesOrCarries(final AnnotationMirror mirror, final String triggerFqn, final Set<String> visited) {

        final String mirrorFqn = mirror.getAnnotationType().toString();

        return triggerFqn.equals(mirrorFqn)
            || MetaAnnotationScope.composes(mirrorFqn)
                && mirror.getAnnotationType().asElement() instanceof final TypeElement nested
                && carriesTrigger(nested, triggerFqn, visited);
    }
}
