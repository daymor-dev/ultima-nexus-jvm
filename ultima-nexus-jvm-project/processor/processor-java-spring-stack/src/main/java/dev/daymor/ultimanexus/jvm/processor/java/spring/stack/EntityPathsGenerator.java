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

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates a {@code {Entity}Paths} utility class exposing
 * type-safe path constants for the entity's filterable properties.
 *
 * <p>
 * Each generated constant is one of:
 * </p>
 * <ul>
 * <li>{@code public static final ScalarPath<T> NAME = ScalarPath.of("name");}
 * — for every {@link QueryableProperty} that resolves to a scalar
 * leaf, including dotted paths
 * ({@code ADDRESS_CITY = ScalarPath.of("address.city")}) and
 * inverse-relationship leaves
 * ({@code TASKS_ID = ScalarPath.of("tasks.id")}). Programmatic
 * usage is identical for forward and inverse paths — the runtime
 * registry transparently rewrites inverse paths to
 * {@code EXISTS} subqueries.</li>
 * <li>{@code public static final RelationPath<Object> DEPARTMENTS = RelationPath.collection("departments");}
 * — for every collection-attribute property, exposing
 * collection-level operators
 * ({@code isEmpty}, {@code sizeEq}, {@code containsValue}) and
 * chaining via {@code
 * dev.daymor.ultimanexus.jvm.application.contract.filter.path.RelationPath#through}.</li>
 * <li>{@code public static final EmbeddablePath<Object> ADDRESS = EmbeddablePath.of("address");}
 * — for every distinct first-segment of a dotted scalar path that
 * is not itself a collection attribute or inverse-relationship
 * prefix. Lets callers chain
 * ({@code CompanyPaths.ADDRESS.through(addressInnerScalar)})
 * into nested paths defined by other generated paths classes.</li>
 * </ul>
 *
 * <p>
 * The generated class complements
 * {@link EntitySpecificationsGenerator} (per-property /
 * per-operator factory methods producing
 * {@code Specification<{Entity}Entity>}). The path-DSL is the
 * preferred entry point for programmatic multi-hop predicates
 * routed through the {@code customSpec} escape hatch — chained
 * paths render via the same persistence primitives as the
 * wire-form surface (chained {@code path.get(...)} for scalar
 * paths, {@code EXISTS} subqueries for collection-boundary
 * crossings).
 * </p>
 *
 * {@snippet :
 *
 * EntityPathsGenerator gen = new EntityPathsGenerator(config, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    EntitySpecificationsGenerator
 * @since  0.9.0
 */
public final class EntityPathsGenerator {

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Dotted-path segment separator. */
    private static final char DOT = '.';

    /** Underscore character used in {@code SCREAMING_SNAKE} constant names. */
    private static final char UNDERSCORE = '_';

    /** Static factory call template: {@code $T.of($S)}. */
    private static final String OF_TEMPLATE = "$T.of($S)";

    /** Static factory call template: {@code $T.collection($S)}. */
    private static final String COLLECTION_TEMPLATE = "$T.collection($S)";

    /** Query configuration the utility is generated from. */
    private final QueryConfig config;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new paths-utility generator.
     *
     * @param queryConfig   the query configuration.
     * @param processorName the canonical processor name written
     *                      to {@code @Generated}.
     */
    public EntityPathsGenerator(final QueryConfig queryConfig, final String processorName) {

        this.config = queryConfig;
        this.processorName = processorName;
    }

    /**
     * Generates the paths utility class as a {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.enabled()) {

            throw new IllegalStateException("QueryConfig must be enabled to generate the paths utility");
        }
        final TypeSpec.Builder builder = TypeSpec.classBuilder(config.pathsSimpleName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generatedAnnotation())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PRIVATE)
                .addCode("// Not instantiable\n")
                .build());

        final Set<String> collectionSegments = collectionSegmentNames();
        final Set<String> inverseSegments = inverseSegmentNames();
        final Map<String, FieldSpec> chainingFields = new LinkedHashMap<>();

        for (final QueryableProperty property: config.properties()) {

            appendLeafField(builder, property);
            registerChainingNode(property, collectionSegments, inverseSegments, chainingFields);
        }

        for (final FieldSpec chainingField: chainingFields.values()) {

            builder.addField(chainingField);
        }
        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private Set<String> collectionSegmentNames() {

        final Set<String> result = new LinkedHashSet<>();

        for (final QueryableProperty property: config.properties()) {

            if (property.shapeKind() == QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE) {

                result.add(property.dottedPath());
            }
        }
        return result;
    }

    private Set<String> inverseSegmentNames() {

        final Set<String> result = new LinkedHashSet<>();

        for (final QueryableProperty property: config.properties()) {

            if (property.shapeKind() != QueryableProperty.ShapeKind.INVERSE_RELATION) {

                continue;
            }
            final int firstDot = property.dottedPath().indexOf(DOT);

            if (firstDot > 0) {

                result.add(property.dottedPath().substring(0, firstDot));
            }
        }
        return result;
    }

    private void appendLeafField(final TypeSpec.Builder builder, final QueryableProperty property) {

        if (property.shapeKind() == QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE) {

            builder.addField(collectionField(property));
            return;
        }
        builder.addField(scalarField(property));
    }

    private static FieldSpec scalarField(final QueryableProperty property) {

        final TypeName boxed = property.javaType().box();
        final ParameterizedTypeName fieldType = ParameterizedTypeName.get(SpringClassNames.SCALAR_PATH, boxed);
        return FieldSpec
            .builder(fieldType, screamingSnake(property.dottedPath()), Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
            .initializer(OF_TEMPLATE, SpringClassNames.SCALAR_PATH, property.dottedPath())
            .build();
    }

    private static FieldSpec collectionField(final QueryableProperty property) {

        final ParameterizedTypeName fieldType
            = ParameterizedTypeName.get(SpringClassNames.RELATION_PATH, ClassName.get(Object.class));
        return FieldSpec
            .builder(fieldType, screamingSnake(property.dottedPath()), Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
            .initializer(COLLECTION_TEMPLATE, SpringClassNames.RELATION_PATH, property.dottedPath())
            .build();
    }

    private static void registerChainingNode(
        final QueryableProperty property, final Set<String> collectionSegments, final Set<String> inverseSegments,
        final Map<String, FieldSpec> chainingFields) {

        final int firstDot = property.dottedPath().indexOf(DOT);

        if (firstDot < 0) {

            return;
        }
        final String firstSegment = property.dottedPath().substring(0, firstDot);

        if (chainingFields.containsKey(firstSegment)) {

            return;
        }

        if (collectionSegments.contains(firstSegment) || inverseSegments.contains(firstSegment)) {

            return;
        }
        chainingFields.put(firstSegment, embeddableField(firstSegment));
    }

    private static FieldSpec embeddableField(final String segment) {

        final ParameterizedTypeName fieldType
            = ParameterizedTypeName.get(SpringClassNames.EMBEDDABLE_PATH, ClassName.get(Object.class));
        return FieldSpec.builder(fieldType, screamingSnake(segment), Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
            .initializer(OF_TEMPLATE, SpringClassNames.EMBEDDABLE_PATH, segment)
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
