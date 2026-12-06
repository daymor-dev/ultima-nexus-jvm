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

import java.util.Set;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.querying.CamelCaseComponentNamingPolicy;
import dev.daymor.ultimanexus.jvm.processor.common.querying.ComponentNamingPolicy;
import dev.daymor.ultimanexus.jvm.processor.common.querying.OperatorNaming;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryOperatorShape;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates a {@code {Entity}Specifications} utility class
 * exposing one static {@code Specification<{Entity}Entity>}
 * factory method per {@code (property, operator)} pair from a
 * {@link QueryConfig}.
 *
 * <p>
 * Each generated method is a one-liner that builds a
 * {@code FilterCriterion} and delegates to
 * {@code CriterionPredicateFactory.render(...)} — the canonical
 * runtime renderer. This keeps escape rules ({@code LIKE}
 * wildcards), null handling ({@code EQ null} → {@code IS NULL}),
 * and value-arity validation centralised in one place. Users
 * compose generated specifications by hand to build hand-rolled
 * filters for queries beyond the typed-record surface.
 * </p>
 *
 * <p>
 * Operator-to-method-shape mapping mirrors the typed record:
 * </p>
 * <ul>
 * <li>{@code EQ}, {@code NEQ}, {@code GT}, {@code GTE},
 * {@code LT}, {@code LTE}, {@code MEMBER_OF} → single-arg of the
 * property type.</li>
 * <li>{@code LIKE}, {@code STARTS_WITH}, {@code ENDS_WITH},
 * {@code CONTAINS} (string substring), the case-insensitive
 * {@code I_*} family, and the {@code NOT_*} negation variants of
 * those → single-arg {@code String}.</li>
 * <li>{@code BETWEEN}, {@code NOT_BETWEEN} → two-arg.</li>
 * <li>{@code IN}, {@code NOT_IN}, {@code CONTAINS_ALL} →
 * {@code Collection<T>} arg.</li>
 * <li>{@code SIZE_*} → single-arg {@code int}.</li>
 * <li>{@code IS_NULL}, {@code IS_NOT_NULL}, {@code IS_EMPTY},
 * {@code IS_NOT_EMPTY} → no-arg.</li>
 * </ul>
 *
 * <p>
 * For relationship-traversed paths ({@code "company.name"}) and
 * embeddable / collection-element paths ({@code "address.city"},
 * {@code "departments.name"}), the dotted path is preserved in the
 * {@code FilterCriterion}; the runtime
 * {@code CriterionPredicateFactory.resolvePath} navigates via
 * chained {@code root.get(...)} calls and the operator branch
 * compiles collection predicates to {@code MEMBER OF} /
 * {@code SIZE} / {@code IS EMPTY} (Hibernate {@code EXISTS}
 * subqueries).
 * </p>
 *
 * {@snippet :
 *
 * EntitySpecificationsGenerator gen = new EntitySpecificationsGenerator(config, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntitySpecificationsGenerator {

    /** Filter contract package. */
    private static final String FILTER_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.filter";

    /** Annotation package — home of the {@code Operator} enum. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** {@code Operator} enum. */
    private static final ClassName OPERATOR_TYPE = ClassName.get(ANNOTATION_PACKAGE, "Operator");

    /** {@code FilterCriterion} record. */
    private static final ClassName CRITERION_TYPE = ClassName.get(FILTER_PACKAGE, "FilterCriterion");

    /** {@code java.util} package. */
    private static final String JAVA_UTIL = "java.util";

    /** {@code java.util.Collection}. */
    private static final ClassName COLLECTION_TYPE = ClassName.get(JAVA_UTIL, "Collection");

    /** {@code java.util.ArrayList}. */
    private static final ClassName ARRAY_LIST_TYPE = ClassName.get(JAVA_UTIL, "ArrayList");

    /** Annotation member {@code "value"} / parameter name. */
    private static final String VALUE = "value";

    /** Render-statement template used by every spec factory. */
    private static final String RENDER_RETURN
        = "return (root, query, builder) -> $T.render(criterion, root, query, builder)";

    /** Operator labels emitted as a unary factory taking the property's typed value. */
    private static final Set<String> UNARY_TYPED_OPS = Set.of("EQ", "NEQ", "GT", "GTE", "LT", "LTE", "MEMBER_OF");

    /** Operator labels emitted as a unary factory taking a {@code String}. */
    private static final Set<String> UNARY_STRING_OPS = Set.of("LIKE", "STARTS_WITH", "ENDS_WITH", "CONTAINS", "I_EQ",
        "I_NEQ", "I_LIKE", "I_STARTS_WITH", "I_ENDS_WITH", "I_CONTAINS", "NOT_LIKE", "NOT_STARTS_WITH", "NOT_ENDS_WITH",
        "NOT_CONTAINS", "NOT_I_LIKE", "NOT_I_STARTS_WITH", "NOT_I_ENDS_WITH", "NOT_I_CONTAINS");

    /** Operator labels emitted as a no-arg factory. */
    private static final Set<String> NULLARY_OPS = Set.of("IS_NULL", "IS_NOT_NULL", "IS_EMPTY", "IS_NOT_EMPTY");

    /** Operator labels emitted as a unary factory taking an {@code int}. */
    private static final Set<String> UNARY_INT_OPS = Set.of("SIZE_EQ", "SIZE_GT", "SIZE_GTE", "SIZE_LT", "SIZE_LTE");

    /** Operator labels emitted as a {@code Collection<T>} factory. */
    private static final Set<String> VARIADIC_OPS
        = Set.of(QueryOperatorShape.IN_LABEL, QueryOperatorShape.NOT_IN_LABEL, QueryOperatorShape.CONTAINS_ALL_LABEL);

    /** Operator labels emitted as a two-arg {@code (low, high)} factory. */
    private static final Set<String> BETWEEN_OPS
        = Set.of(QueryOperatorShape.BETWEEN_LABEL, QueryOperatorShape.NOT_BETWEEN_LABEL);

    /** Query configuration the utility is generated from. */
    private final QueryConfig config;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** Naming policy for spec-method names — defaults to camelCase. */
    private final ComponentNamingPolicy namingPolicy;

    /**
     * Creates a new specifications-utility generator with the
     * default {@link CamelCaseComponentNamingPolicy}.
     *
     * @param queryConfig   the query configuration.
     * @param processorName the canonical processor name written
     *                      to {@code @Generated}.
     */
    public EntitySpecificationsGenerator(final QueryConfig queryConfig, final String processorName) {

        this.config = queryConfig;
        this.processorName = processorName;
        this.namingPolicy = new CamelCaseComponentNamingPolicy();
    }

    /**
     * Generates the specifications utility class as a
     * {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.enabled()) {

            throw new IllegalStateException("QueryConfig must be enabled to generate the specifications utility");
        }
        final ClassName entityType = ClassName.get(config.packageName(), config.entityClassSimpleName());

        final TypeSpec.Builder builder = TypeSpec.classBuilder(config.specificationsSimpleName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generatedAnnotation())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PRIVATE)
                .addCode("// Not instantiable\n")
                .build());

        for (final QueryableProperty property: config.properties()) {

            for (final String operatorName: property.operators()) {

                appendMethods(builder, entityType, property, operatorName);
            }
        }
        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void appendMethods(
        final TypeSpec.Builder builder, final ClassName entityType, final QueryableProperty property,
        final String operatorName) {

        final String methodName
            = namingPolicy.componentName(property.dottedPath(), OperatorNaming.pascal(operatorName));
        final TypeName boxedType = property.javaType().box();
        final ParameterizedTypeName specType = ParameterizedTypeName.get(SpringClassNames.SPECIFICATION, entityType);
        final TypeName unaryArgType = unaryArgumentType(operatorName, boxedType);

        if (unaryArgType != null) {

            builder.addMethod(unaryFactory(methodName, specType, property, operatorName, unaryArgType));
        } else if (NULLARY_OPS.contains(operatorName)) {

            builder.addMethod(nullaryFactory(methodName, specType, property, operatorName));
        } else {

            appendCardinalSpec(builder, specType, property, boxedType, methodName, operatorName);
        }
    }

    private static @Nullable TypeName unaryArgumentType(final String operatorName, final TypeName boxedType) {

        TypeName result = null;

        if (UNARY_TYPED_OPS.contains(operatorName)) {

            result = boxedType;
        } else if (UNARY_STRING_OPS.contains(operatorName)) {

            result = ClassName.get(String.class);
        } else if (UNARY_INT_OPS.contains(operatorName)) {

            result = ClassName.get(Integer.class);
        }
        return result;
    }

    private void appendCardinalSpec(
        final TypeSpec.Builder builder, final ParameterizedTypeName specType, final QueryableProperty property,
        final TypeName boxedType, final String methodName, final String operatorName) {

        if (BETWEEN_OPS.contains(operatorName)) {

            builder.addMethod(betweenFactory(methodName, specType, property, operatorName, boxedType));
            return;
        }

        if (VARIADIC_OPS.contains(operatorName)) {

            builder.addMethod(variadicFactory(methodName, specType, property, operatorName, boxedType));
        }
    }

    private MethodSpec unaryFactory(
        final String methodName, final ParameterizedTypeName specType, final QueryableProperty property,
        final String operatorName, final TypeName argType) {

        return MethodSpec.methodBuilder(methodName)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(specType)
            .addParameter(ParameterSpec.builder(argType, VALUE).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T criterion = $T.of($S, $T.$L, value)", CRITERION_TYPE, CRITERION_TYPE,
                property.dottedPath(), OPERATOR_TYPE, operatorName)
            .addStatement(RENDER_RETURN, SpringClassNames.CRITERION_PREDICATE_FACTORY)
            .build();
    }

    private MethodSpec betweenFactory(
        final String methodName, final ParameterizedTypeName specType, final QueryableProperty property,
        final String operatorName, final TypeName argType) {

        return MethodSpec.methodBuilder(methodName)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(specType)
            .addParameter(ParameterSpec.builder(argType, "low").addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(argType, "high").addModifiers(Modifier.FINAL).build())
            .addStatement("final $T criterion = $T.of($S, $T.$L, low, high)", CRITERION_TYPE, CRITERION_TYPE,
                property.dottedPath(), OPERATOR_TYPE, operatorName)
            .addStatement(RENDER_RETURN, SpringClassNames.CRITERION_PREDICATE_FACTORY)
            .build();
    }

    private MethodSpec variadicFactory(
        final String methodName, final ParameterizedTypeName specType, final QueryableProperty property,
        final String operatorName, final TypeName argType) {

        return MethodSpec.methodBuilder(methodName)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(specType)
            .addParameter(ParameterSpec.builder(ParameterizedTypeName.get(COLLECTION_TYPE, argType), "values")
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("final $T criterion = $T.in($S, $T.$L, new $T<>(values))", CRITERION_TYPE, CRITERION_TYPE,
                property.dottedPath(), OPERATOR_TYPE, operatorName, ARRAY_LIST_TYPE)
            .addStatement(RENDER_RETURN, SpringClassNames.CRITERION_PREDICATE_FACTORY)
            .build();
    }

    private MethodSpec nullaryFactory(
        final String methodName, final ParameterizedTypeName specType, final QueryableProperty property,
        final String operatorName) {

        return MethodSpec.methodBuilder(methodName)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(specType)
            .addStatement("final $T criterion = $T.of($S, $T.$L)", CRITERION_TYPE, CRITERION_TYPE,
                property.dottedPath(), OPERATOR_TYPE, operatorName)
            .addStatement(RENDER_RETURN, SpringClassNames.CRITERION_PREDICATE_FACTORY)
            .build();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
