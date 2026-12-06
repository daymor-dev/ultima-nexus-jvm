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

package dev.daymor.ultimanexus.jvm.processor.source.javac;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.type.TypeMirror;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.MetaAnnotationScope;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Resolves annotations on a Java element, following meta-annotations.
 *
 * <p>
 * A directly written annotation wins over one reached through a
 * meta-annotation. The walk descends into every annotation outside the
 * language platform, so an application's own bundle — declared in its own
 * package and meta-annotated with framework annotations — resolves exactly
 * like a framework bundle. Each annotation is visited once, so a composition
 * cycle terminates.
 * </p>
 *
 * {@snippet :
 *
 * Optional<SourceAnnotation> secured = JavacAnnotationLookup.find(element, securedFqn);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavacAnnotationLookup {

    private JavacAnnotationLookup() {

        // Not instantiable
    }

    /**
     * Returns every annotation written directly on the element.
     *
     * @param  element the annotated element
     * @return         the declared annotations
     */
    static List<SourceAnnotation> declared(final Element element) {

        final List<SourceAnnotation> collected = new ArrayList<>();
        final Set<String> seen = new HashSet<>();

        for (final AnnotationMirror mirror: allMirrors(element)) {

            if (seen.add(mirror.getAnnotationType().toString())) {

                collected.add(new JavacSourceAnnotation(mirror));
            }
        }
        return List.copyOf(collected);
    }

    /**
     * Returns the declaration-site and type-use mirrors of an element.
     *
     * <p>
     * A type-use annotation such as {@code @Nullable} on a record component
     * lands on the component's type rather than on the component itself, so
     * reading only the declaration site would miss it entirely.
     * </p>
     *
     * @param  element the annotated element
     * @return         every mirror written at either position
     */
    private static List<AnnotationMirror> allMirrors(final Element element) {

        final List<AnnotationMirror> mirrors = new ArrayList<>(element.getAnnotationMirrors());
        final TypeMirror type = element.asType();

        // javac leaves the type unset on a declaration it could not resolve, and a
        // declaration with no type carries no type-use annotations to read.
        if (type != null) {

            mirrors.addAll(type.getAnnotationMirrors());
        }
        return mirrors;
    }

    /**
     * Finds an annotation by qualified name, following meta-annotations.
     *
     * @param  element       the annotated element
     * @param  qualifiedName the annotation's fully qualified name
     * @return               the annotation, or empty when absent
     */
    static Optional<SourceAnnotation> find(final Element element, final String qualifiedName) {

        final List<AnnotationMirror> mirrors = allMirrors(element);
        AnnotationMirror found = null;

        for (final AnnotationMirror mirror: mirrors) {

            if (mirror.getAnnotationType().toString().equals(qualifiedName)) {

                found = mirror;
                break;
            }
        }

        if (found == null) {

            found = findMeta(mirrors, qualifiedName, new HashSet<>());
        }
        return Optional.ofNullable(found).map(JavacSourceAnnotation::new);
    }

    private static @Nullable AnnotationMirror findMeta(
        final List<? extends AnnotationMirror> mirrors, final String targetFqn, final Set<String> visited) {

        for (final AnnotationMirror mirror: mirrors) {

            final String mirrorFqn = mirror.getAnnotationType().toString();

            if (!MetaAnnotationScope.composes(mirrorFqn) || !visited.add(mirrorFqn)) {

                continue;
            }
            final List<? extends AnnotationMirror> metaMirrors
                = mirror.getAnnotationType().asElement().getAnnotationMirrors();

            for (final AnnotationMirror meta: metaMirrors) {

                if (meta.getAnnotationType().toString().equals(targetFqn)) {

                    return meta;
                }
            }
            final AnnotationMirror nested = findMeta(metaMirrors, targetFqn, visited);

            if (nested != null) {

                return nested;
            }
        }
        return null;
    }
}
