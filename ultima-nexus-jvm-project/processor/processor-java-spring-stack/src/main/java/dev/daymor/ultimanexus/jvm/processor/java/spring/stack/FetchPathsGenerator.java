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

import java.util.LinkedHashSet;
import java.util.Set;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

/**
 * Generates a {@code {Entity}FetchPaths} utility class exposing
 * the relationship paths that can appear in a fetch plan
 * (wire-form {@code ?expand=...} or programmatic
 * {@code dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan}).
 *
 * <p>
 * Each generated constant is a {@code String} matching a dotted
 * relationship path the entity exposes:
 * </p>
 * <ul>
 * <li>{@code public static final String TAGS = "tags";} — for
 * each {@code COLLECTION_ATTRIBUTE} property.</li>
 * <li>{@code public static final String COMPANY = "company";} —
 * for each first-segment of a dotted scalar / collection-element
 * path that isn't itself a collection attribute. These are the
 * singular relationships and embeddables reachable from the
 * entity.</li>
 * </ul>
 *
 * <p>
 * Generated constants are intended for use in {@code customSpec}
 * beans and {@code @Queryable(defaultExpand = ...)} declarations:
 * </p>
 *
 * {@snippet :
 *
 * FetchPathsGenerator gen = new FetchPathsGenerator(config, "proc.Name");
 *
 * JavaFile file = gen.generate();
 *
 * // Produces, e.g.:
 * // public static final String COMPANY = "company";
 * // public static final String TAGS = "tags";
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityPathsGenerator
 * @since  0.9.0
 */
public final class FetchPathsGenerator {

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Dotted-path segment separator. */
    private static final char DOT = '.';

    /** Underscore character used in {@code SCREAMING_SNAKE} constant names. */
    private static final char UNDERSCORE = '_';

    /** Constant initializer template emitting a string literal. */
    private static final String STRING_LITERAL_TEMPLATE = "$S";

    /** Query configuration the utility is generated from. */
    private final QueryConfig config;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new fetch-paths-utility generator.
     *
     * @param queryConfig   the query configuration.
     * @param processorName the canonical processor name written to
     *                      {@code @Generated}.
     */
    public FetchPathsGenerator(final QueryConfig queryConfig, final String processorName) {

        this.config = queryConfig;
        this.processorName = processorName;
    }

    /**
     * Generates the fetch-paths utility class as a {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.enabled()) {

            throw new IllegalStateException("QueryConfig must be enabled to generate the fetch-paths utility");
        }
        final TypeSpec.Builder builder = TypeSpec.classBuilder(config.fetchPathsSimpleName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generatedAnnotation())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PRIVATE)
                .addCode("// Not instantiable\n")
                .build());

        final Set<String> emitted = new LinkedHashSet<>();
        final Set<String> collectionSegments = collectCollectionSegments();
        appendCollectionFields(builder, collectionSegments, emitted);
        appendNonCollectionFirstSegmentFields(builder, collectionSegments, emitted);

        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private Set<String> collectCollectionSegments() {

        final Set<String> collectionSegments = new LinkedHashSet<>();

        for (final QueryableProperty property: config.properties()) {

            if (property.shapeKind() == QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE) {

                collectionSegments.add(property.dottedPath());
            }
        }
        return collectionSegments;
    }

    private static void appendCollectionFields(
        final TypeSpec.Builder builder, final Set<String> collectionSegments, final Set<String> emitted) {

        for (final String collection: collectionSegments) {

            if (emitted.add(collection)) {

                builder.addField(stringConstant(collection));
            }
        }
    }

    private void appendNonCollectionFirstSegmentFields(
        final TypeSpec.Builder builder, final Set<String> collectionSegments, final Set<String> emitted) {

        for (final QueryableProperty property: config.properties()) {

            final int firstDot = property.dottedPath().indexOf(DOT);

            if (firstDot < 0) {

                continue;
            }
            final String firstSegment = property.dottedPath().substring(0, firstDot);

            if (collectionSegments.contains(firstSegment) || !emitted.add(firstSegment)) {

                continue;
            }
            builder.addField(stringConstant(firstSegment));
        }
    }

    private static FieldSpec stringConstant(final String value) {

        return FieldSpec
            .builder(ClassName.get(String.class), screamingSnake(value), Modifier.PUBLIC, Modifier.STATIC,
                Modifier.FINAL)
            .initializer(STRING_LITERAL_TEMPLATE, value)
            .build();
    }

    private static String screamingSnake(final String dottedOrCamel) {

        final StringBuilder out = new StringBuilder(dottedOrCamel.length() + 4);

        for (int idx = 0; idx < dottedOrCamel.length(); idx++) {

            final char chr = dottedOrCamel.charAt(idx);

            if (chr == DOT) {

                out.append(UNDERSCORE);
                continue;
            }

            if (Character.isUpperCase(chr) && idx > 0 && out.charAt(out.length() - 1) != UNDERSCORE) {

                out.append(UNDERSCORE);
            }
            out.append(Character.toUpperCase(chr));
        }
        return out.toString();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
