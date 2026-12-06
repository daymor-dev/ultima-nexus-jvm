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

import java.util.Optional;

import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * The javac reads the {@link JavacSourceEnvironment} answers about one
 * source element: its Javadoc, whether it declares a constructor, and the
 * javac {@link Element} behind a neutral {@link SourceElement}.
 *
 * {@snippet :
 *
 * final JavacElementQueries queries = new JavacElementQueries(processingEnv.getElementUtils());
 *
 * final boolean explicit = queries.declaresConstructor(type);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavacElementQueries {

    /** The compiler's element utilities. */
    private final Elements elements;

    /**
     * Creates the queries over the compiler's element utilities.
     *
     * @param elements the compiler's element utilities.
     */
    JavacElementQueries(final Elements elements) {

        this.elements = elements;
    }

    /**
     * The Javadoc of an element, when it has one and comes from javac.
     *
     * @param  element the element.
     * @return         its Javadoc, or empty.
     */
    Optional<String> docComment(final SourceElement element) {

        final Element unwrapped = unwrap(element);

        if (unwrapped == null) {

            return Optional.empty();
        }
        return Optional.ofNullable(elements.getDocComment(unwrapped));
    }

    /**
     * Whether a type declares a constructor in its source, rather than only
     * the default one the compiler adds. A type javac did not read is
     * assumed to declare one, so nothing is generated in its place.
     *
     * @param  type the type.
     * @return      {@code true} when a constructor is written in the source.
     */
    boolean declaresConstructor(final SourceType type) {

        final Element unwrapped = unwrap(type);

        return unwrapped == null
            || ElementFilter.constructorsIn(unwrapped.getEnclosedElements()).stream().anyMatch(this::isExplicit);
    }

    /**
     * The javac element behind a neutral source element.
     *
     * @param  element the neutral element.
     * @return         the javac element, or {@code null} when the element did not come from javac.
     */
    static @Nullable Element unwrap(final SourceElement element) {

        return switch (element) {

            case final JavacSourceType type -> type.typeElement();
            case final JavacSourceMethod method -> method.executableElement();
            case final JavacSourceProperty property -> property.declaringElement();
            default -> null;
        };
    }

    private boolean isExplicit(final ExecutableElement constructor) {

        return elements.getOrigin(constructor) == Elements.Origin.EXPLICIT;
    }
}
