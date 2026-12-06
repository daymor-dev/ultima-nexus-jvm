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

package dev.daymor.ultimanexus.jvm.processor.source;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import com.squareup.javapoet.AnnotationSpec;

/**
 * Common contract for anything in source that can carry annotations.
 *
 * <p>
 * Both {@link SourceType} and {@link SourceProperty} extend this, so a reader
 * that only needs "the name and the annotations" can accept the base type and
 * work against a class or a property interchangeably.
 * </p>
 *
 * {@snippet :
 *
 * boolean nullable = element.hasAnnotation("org.jspecify.annotations.Nullable");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SourceElement {

    /**
     * Returns the declaration's simple name.
     *
     * @return the simple name
     */
    String simpleName();

    /**
     * Returns every annotation written directly on this declaration.
     *
     * @return the declared annotations, never {@code null}
     */
    List<SourceAnnotation> annotations();

    /**
     * Finds an annotation by fully qualified name, following meta-annotations.
     *
     * <p>
     * A directly written annotation takes precedence over one reached through a
     * meta-annotation, matching the precedence the Java readers already apply.
     * </p>
     *
     * @param  qualifiedName the annotation's fully qualified name
     * @return               the annotation, or empty when not present
     */
    Optional<SourceAnnotation> annotation(String qualifiedName);

    /**
     * Returns every annotation this declaration carries, directly or through
     * the profiles written on it, each qualified name once.
     *
     * <p>
     * This is the view a reader dispatching over "every annotation present"
     * needs: {@link #annotations()} alone misses what an application's profile
     * contributes. Precedence matches {@link #annotation(String)}: a directly
     * written annotation wins over one a profile carries.
     * </p>
     *
     * {@snippet :
     *
     * for (SourceAnnotation annotation: type.composedAnnotations()) {
     *
     *     dispatch(annotation);
     * }
     * }
     *
     * @return the direct annotations followed by those the profiles carry,
     *         never {@code null}
     */
    default List<SourceAnnotation> composedAnnotations() {

        return MetaAnnotationScope.expand(annotations());
    }

    /**
     * Indicates whether this declaration carries the given annotation, directly
     * or through a meta-annotation.
     *
     * @param  qualifiedName the annotation's fully qualified name
     * @return               {@code true} when the annotation is present
     */
    default boolean hasAnnotation(final String qualifiedName) {

        return annotation(qualifiedName).isPresent();
    }

    /**
     * Returns this declaration's annotations ready to be copied verbatim onto
     * generated code.
     *
     * <p>
     * This is distinct from {@link #annotations()}, which reads known attributes
     * by name. Propagating a user's annotation means reproducing it whole —
     * every attribute, including ones the framework has no knowledge of — so
     * each backend builds the specs from its own compiler's representation.
     * </p>
     *
     * <p>
     * Exclusion is decided per annotation rather than by a package set, because
     * an annotation the generator later reads attributes from has to survive a
     * filter that would otherwise drop its whole package. Reconstructing such an
     * annotation afterwards is not equivalent: its attributes would be lost.
     * </p>
     *
     * @param  propagated decides, from an annotation's fully qualified name,
     *                    whether it is copied
     * @return            the annotations to emit, never {@code null}
     */
    List<AnnotationSpec> annotationSpecs(Predicate<String> propagated);
}
