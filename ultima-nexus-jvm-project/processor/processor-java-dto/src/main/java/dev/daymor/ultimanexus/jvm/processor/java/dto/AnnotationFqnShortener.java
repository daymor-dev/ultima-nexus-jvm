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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.CodeBlock;

/**
 * Helper that extracts and rewrites fully qualified type references
 * embedded inside {@link AnnotationSpec} member values.
 *
 * <p>
 * JavaPoet renders {@code $T.class}-style placeholders in
 * {@link CodeBlock} values as fully qualified names because it
 * has no compile-time view of the consuming file's imports. The
 * hand-rendered {@link DtoRecordGenerator} consequently sees member
 * values like {@code com.example.groups.OnCreate.class} instead of
 * the desired {@code OnCreate.class} + top-of-file import. This
 * helper bridges that gap: callers feed each emitted annotation
 * through {@link #collectImports} to register FQN references and
 * through {@link #shortenFqns} when rendering the member value.
 * </p>
 *
 * {@snippet :
 * Set<String> imports = new LinkedHashSet<>();
 *
 * for (AnnotationSpec annotation: property.annotations()) {
 *
 *     AnnotationFqnShortener.collectImports(annotation, imports);
 * }
 *
 * String shortened = AnnotationFqnShortener.shortenFqns(codeBlock.toString());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AnnotationFqnShortener {

    /** Java-language package, skipped from generated imports. */
    private static final String JAVA_LANG_PACKAGE = "java.lang";

    /**
     * Matches a Java type reference in a rendered annotation member
     * value — a dotted lower-case package followed by an
     * upper-case simple name (and optional further nested-class
     * segments). The leading {@code \b} guard avoids false positives
     * on identifiers that happen to start with a lower-case dotted
     * prefix.
     */
    private static final Pattern JAVA_FQN
        = Pattern.compile("\\b((?:[a-z_][a-zA-Z0-9_]*\\.)+)([A-Z][A-Za-z0-9_]*(?:\\.[A-Z][A-Za-z0-9_]*)*)\\b");

    private AnnotationFqnShortener() {

        // Not instantiable
    }

    /**
     * Scans an annotation's member values for fully qualified type
     * references and adds them to the import sink so the top-of-file
     * import list mirrors what the rendered member values use as
     * simple names.
     *
     * @param annotation the annotation whose member-value FQNs to
     *                   collect
     * @param sink       the import sink, mutated in place
     */
    static void collectImports(final AnnotationSpec annotation, final Set<String> sink) {

        for (final List<CodeBlock> values: annotation.members.values()) {

            for (final CodeBlock value: values) {

                final Matcher matcher = JAVA_FQN.matcher(value.toString());

                while (matcher.find()) {

                    final String pkg = matcher.group(1);
                    final String simple = matcher.group(2);
                    final String pkgTrimmed = pkg.substring(0, pkg.length() - 1);

                    if (!JAVA_LANG_PACKAGE.equals(pkgTrimmed)) {

                        sink.add(pkgTrimmed + '.' + topLevelSegment(simple));
                    }
                }
            }
        }
    }

    /**
     * Rewrites a rendered member-value string so every Java type
     * FQN inside it collapses to its simple name. Callers should
     * pair this with {@link #collectImports} so the simple names are
     * resolvable.
     *
     * @param  rendered the rendered member-value text (as produced
     *                  by {@link CodeBlock#toString()})
     * @return          the same text with FQNs shortened
     */
    static String shortenFqns(final String rendered) {

        final Matcher matcher = JAVA_FQN.matcher(rendered);
        final StringBuilder out = new StringBuilder(rendered.length());

        while (matcher.find()) {

            matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group(2)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String topLevelSegment(final String simple) {

        final int dot = simple.indexOf('.');

        if (dot < 0) {

            return simple;
        }
        return simple.substring(0, dot);
    }
}
