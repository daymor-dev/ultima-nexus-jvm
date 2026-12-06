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

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decides which annotations a meta-annotation walk descends into, and expands
 * a declaration's profiles into the annotations they carry.
 *
 * <p>
 * An annotation composes others by carrying them as meta-annotations: the
 * framework's own bundles do, and so does an application's bundle declared in
 * its own package — {@code @TeamCrud} carrying {@code @GenerateStack} and
 * {@code @Secured}. A walk therefore descends into any annotation, whatever
 * package declares it, except the language platform's own: the
 * {@code java.*}, {@code javax.*}, {@code jdk.*} and {@code kotlin.*}
 * annotations describe annotations ({@code @Retention}, {@code @Target},
 * {@code @Documented}) and never compose framework ones, so descending into
 * them only costs a scan.
 * </p>
 *
 * {@snippet :
 *
 * if (MetaAnnotationScope.composes(annotation.qualifiedName()) && visited.add(annotation.qualifiedName())) {
 *
 *     walk(annotation.metaAnnotations());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MetaAnnotationScope {

    /** The platform namespaces whose annotations never compose framework annotations. */
    private static final List<String> PLATFORM_PREFIXES = List.of("java.", "javax.", "jdk.", "kotlin.");

    private MetaAnnotationScope() {

        // Not instantiable
    }

    /**
     * Reports whether a meta-annotation walk descends into the annotation.
     *
     * {@snippet :
     *
     * MetaAnnotationScope.composes("com.acme.TeamCrud");              // true
     * MetaAnnotationScope.composes("java.lang.annotation.Retention"); // false
     * }
     *
     * @param  qualifiedName the annotation's fully qualified name
     * @return               {@code true} unless the annotation belongs to the
     *                       language platform
     */
    public static boolean composes(final String qualifiedName) {

        return PLATFORM_PREFIXES.stream().noneMatch(qualifiedName::startsWith);
    }

    /**
     * Returns the annotations a declaration carries, directly or through the
     * profiles written on it, each qualified name once.
     *
     * <p>
     * The directly written annotations come first, then each profile's
     * constituents in the order the profiles are written, a nested profile's
     * right after the profile carrying it. Keeping the first occurrence of each
     * name therefore gives the same precedence as a lookup by name: an
     * annotation written on the declaration overrides one a profile carries,
     * and a profile overrides the profiles it composes. The language platform's
     * own meta-annotations ({@code @Retention}, {@code @Target}) describe the
     * profiles rather than compose them, so they are not collected.
     * </p>
     *
     * {@snippet :
     *
     * // @TeamApi carries @GenerateStack and @ExposeMessaging(destination = "teams")
     * List<SourceAnnotation> all = MetaAnnotationScope.expand(type.annotations());
     * // [@TeamApi, @GenerateStack, @ExposeMessaging]
     * }
     *
     * @param  direct the annotations written directly on the declaration
     * @return        the direct annotations followed by those the profiles
     *                carry, never {@code null}
     */
    public static List<SourceAnnotation> expand(final List<SourceAnnotation> direct) {

        final Map<String, SourceAnnotation> collected = new LinkedHashMap<>();

        for (final SourceAnnotation annotation: direct) {

            collected.putIfAbsent(annotation.qualifiedName(), annotation);
        }
        collectConstituents(direct, collected, new HashSet<>());
        return List.copyOf(collected.values());
    }

    private static void collectConstituents(
        final List<SourceAnnotation> annotations, final Map<String, SourceAnnotation> collected,
        final Set<String> visited) {

        for (final SourceAnnotation annotation: annotations) {

            final String name = annotation.qualifiedName();

            if (!composes(name) || !visited.add(name)) {

                continue;
            }
            final List<SourceAnnotation> metas = annotation.metaAnnotations();

            for (final SourceAnnotation meta: metas) {

                if (composes(meta.qualifiedName())) {

                    collected.putIfAbsent(meta.qualifiedName(), meta);
                }
            }
            collectConstituents(metas, collected, visited);
        }
    }
}
