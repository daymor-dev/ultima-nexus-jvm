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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.type.TypeMirror;

import com.squareup.javapoet.AnnotationSpec;

/**
 * Copies the annotations written on a Java declaration into emittable specs.
 *
 * <p>
 * Both the element and its type are read, because a {@code TYPE_USE} annotation
 * attaches to the type rather than the element; a declaration annotated
 * {@code @Nullable String name} would otherwise lose the annotation. The first
 * occurrence of a name wins, so an annotation reachable from both places is
 * emitted once.
 * </p>
 *
 * {@snippet :
 *
 * List<AnnotationSpec> specs = JavacAnnotationSpecs.copy(element, name -> !name.startsWith("lombok"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavacAnnotationSpecs {

    private JavacAnnotationSpecs() {

        // Not instantiable
    }

    /**
     * Copies an element's annotations, keeping those the predicate accepts.
     *
     * @param  element    the annotated declaration
     * @param  propagated decides whether an annotation is copied
     * @return            the specs, in declaration order
     */
    static List<AnnotationSpec> copy(final Element element, final Predicate<String> propagated) {

        final Map<String, AnnotationSpec> specs = new LinkedHashMap<>();
        collect(element.getAnnotationMirrors(), propagated, specs);
        final TypeMirror type = element.asType();

        // javac leaves the type unset on a declaration it could not resolve, and a
        // declaration with no type carries no type-use annotations to copy.
        if (type != null) {

            collect(type.getAnnotationMirrors(), propagated, specs);
        }
        return List.copyOf(specs.values());
    }

    private static void collect(
        final List<? extends AnnotationMirror> mirrors, final Predicate<String> propagated,
        final Map<String, AnnotationSpec> specs) {

        for (final AnnotationMirror mirror: mirrors) {

            final String qualifiedName = mirror.getAnnotationType().asElement().toString();

            if (!specs.containsKey(qualifiedName) && propagated.test(qualifiedName)) {

                specs.put(qualifiedName, AnnotationSpec.get(mirror));
            }
        }
    }
}
