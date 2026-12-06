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

package dev.daymor.ultimanexus.jvm.processor.common.element;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Provides annotation inspection utilities for source declarations.
 *
 * <p>
 * This utility class collects the annotations a declaration carries so they
 * can be propagated onto generated code, and detects declarations a generator
 * already produced.
 * </p>
 *
 * {@snippet :
 *
 * List<AnnotationSpec> annotations = ElementInspector.collectAnnotations(element, Set.of("lombok"));
 *
 * if (ElementInspector.isGenerated(type)) {
 *
 *     return; // Skip already-generated types
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ElementInspector {

    /**
     * The framework's {@code @Masked} annotation. It is normally
     * inside an excluded package, but the {@code toString} generator
     * reads its strategy at codegen time, so it must survive the
     * package-exclusion filter. Its {@code SOURCE} retention means
     * it never reaches the generated class file.
     */
    private static final String MASKED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Masked";

    private ElementInspector() {

        // Not instantiable
    }

    /**
     * Collects the annotations to propagate from a language-neutral
     * declaration.
     *
     * <p>
     * Each backend reproduces an annotation from its own compiler's
     * representation, so the exclusion decision is all this shares with the
     * element-based overload: the same package prefixes, and the same
     * carve-out for the annotation the generator later reads attributes from.
     * </p>
     *
     * {@snippet :
     *
     * List<AnnotationSpec> annotations = ElementInspector.collectAnnotations(element, Set.of("lombok"));
     * }
     *
     * @param  element          the declaration to inspect
     * @param  excludedPackages package prefixes to exclude
     * @return                  the collected annotation specs
     */
    public static List<AnnotationSpec> collectAnnotations(
        final @Nullable SourceElement element, final Set<String> excludedPackages) {

        if (element == null) {

            return List.of();
        }
        return element.annotationSpecs(qualifiedName -> !isExcluded(qualifiedName, excludedPackages));
    }

    private static boolean isExcluded(final String qualifiedName, final Set<String> excludedPackages) {

        if (MASKED_FQN.equals(qualifiedName)) {

            return false;
        }

        for (final String prefix: excludedPackages) {

            if (qualifiedName.startsWith(prefix)) {

                return true;
            }
        }
        return false;
    }

    /**
     * Reports whether a language-neutral declaration was itself emitted by a
     * generator.
     *
     * <p>
     * The marker is matched on its simple name because each source language
     * stamps generated code with the {@code @Generated} of its own platform,
     * and a processor must skip its own previous output regardless of which
     * one produced it.
     * </p>
     *
     * {@snippet :
     *
     * if (ElementInspector.isGenerated(sourceType)) {
     *
     *     return; // Skip already-generated types
     * }
     * }
     *
     * @param  type the declaration to inspect
     * @return      {@code true} when the declaration carries a
     *              {@code @Generated} marker
     */
    public static boolean isGenerated(final SourceType type) {

        return type.annotations()
            .stream()
            .anyMatch(annotation -> isGeneratedMarker(simpleNameOf(annotation.qualifiedName())));
    }

    private static boolean isGeneratedMarker(final String simpleName) {

        return ProcessorClassNames.GENERATED.simpleName().equals(simpleName);
    }

    private static String simpleNameOf(final String qualifiedName) {

        final int lastDot = qualifiedName.lastIndexOf('.');

        if (lastDot < 0) {

            return qualifiedName;
        }
        return qualifiedName.substring(lastDot + 1);
    }
}
