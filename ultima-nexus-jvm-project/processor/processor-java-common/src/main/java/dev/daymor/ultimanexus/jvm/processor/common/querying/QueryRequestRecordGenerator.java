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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Generates a typed {@code {Entity}FilterRequest} record from a
 * {@link QueryConfig}.
 *
 * <p>
 * The generated record has one nullable component per
 * {@code (property, operator)} pair: e.g. {@code nameEq},
 * {@code nameStartsWith}, {@code statusIn}, {@code companyIdEq}
 * (relationship-id auto-registration), {@code companyNameStartsWith}
 * (one-hop traversal), {@code addressCityEq} (embeddable leaf),
 * {@code departmentsNameEq} (relationship-collection leaf),
 * {@code tagsMemberOf} (element-collection membership). The record
 * implements {@code TypedFilterRequest} and folds
 * non-null components into a framework-neutral
 * {@code FilterRequest} via {@code toFilterRequest()}, which the
 * persistence chain consumes through {@code FilterSpecificationBuilder}.
 * </p>
 *
 * <p>
 * The generated record is vendor-neutral: it imports only
 * {@code java.util.*}, {@code jspecify}, and the framework filter
 * contracts. No Spring, no JPA, no springdoc imports — the same
 * record can be bound by any framework that supports record data
 * binding.
 * </p>
 *
 * <p>
 * Records are emitted as raw source text through
 * {@link dev.daymor.ultimanexus.jvm.processor.source.SourceOutput#writeSource(String, String, dev.daymor.ultimanexus.jvm.processor.source.SourceElement)}
 * because JavaPoet 1.13 has no native record support.
 * </p>
 *
 * {@snippet :
 *
 * QueryRequestRecordGenerator gen = new QueryRequestRecordGenerator(config, "proc.Name");
 *
 * gen.write(filer);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.GodClass", "PMD.TooManyMethods"
})
public final class QueryRequestRecordGenerator {

    /** Filter contract package. */
    private static final String FILTER_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.filter";

    /** Annotation package — home of the {@code Operator} enum. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** Fully-qualified {@code TypedFilterRequest}. */
    private static final String TYPED_FILTER_REQUEST_FQN = FILTER_PACKAGE + ".TypedFilterRequest";

    /** Fully-qualified {@code FilterRequest}. */
    private static final String FILTER_REQUEST_FQN = FILTER_PACKAGE + ".FilterRequest";

    /** Fully-qualified {@code FilterCriterion}. */
    private static final String FILTER_CRITERION_FQN = FILTER_PACKAGE + ".FilterCriterion";

    /** Fully-qualified {@code Operator}. */
    private static final String OPERATOR_FQN = ANNOTATION_PACKAGE + ".Operator";

    /** Fully-qualified {@code @Nullable} (jspecify). */
    private static final String NULLABLE_FQN = "org.jspecify.annotations.Nullable";

    /** Fully-qualified {@code @Generated} from JSR-269. */
    private static final String GENERATED_FQN = "javax.annotation.processing.Generated";

    /** Wire-form name of the top-level OR-composition flag emitted as a record component. */
    private static final String OR_FLAG_NAME = "or";

    /**
     * Synthetic operator label carried by the top-level OR-flag component so the criterion-emission
     * loop knows to skip it (the flag does not contribute a
     * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion}).
     */
    private static final String OR_FLAG_LABEL = "_OR_FLAG";

    /** Indentation prefix for the {@code if} guards inside the toFilterRequest body. */
    private static final String IF_GUARD = "        if (";

    /** Trailing fragment closing a unary null-guard. */
    private static final String UNARY_NULL_TAIL = " != null) {\n";

    /** Lead-in for a {@code criteria.add(FilterCriterion.of(...))} statement. */
    private static final String CRITERION_OF_LEADIN = "            criteria.add(FilterCriterion.of(\"";

    /** Lead-in for a {@code criteria.add(FilterCriterion.in(...))} statement. */
    private static final String CRITERION_IN_LEADIN = "            criteria.add(FilterCriterion.in(\"";

    /** Trailing fragment closing the criterion call and its enclosing block. */
    private static final String CRITERION_CLOSE_BLOCK = "));\n        }\n";

    /** Fragment introducing the operator literal in a criterion call. */
    private static final String OPERATOR_FRAGMENT = "\", Operator.";

    /** Query configuration the record is generated from. */
    private final QueryConfig config;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** Active naming policy for typed-record component wire-names. */
    private final ComponentNamingPolicy namingPolicy;

    /**
     * Creates a new typed query-record generator using the default
     * {@link CamelCaseComponentNamingPolicy}.
     *
     * @param queryConfig   the query configuration.
     * @param processorName the canonical processor name written
     *                      to {@code @Generated}.
     */
    public QueryRequestRecordGenerator(final QueryConfig queryConfig, final String processorName) {

        this(queryConfig, processorName, new CamelCaseComponentNamingPolicy());
    }

    /**
     * Creates a new typed query-record generator with an explicit
     * naming policy — used by non-Spring backends following a
     * different component-name convention.
     *
     * @param queryConfig           the query configuration.
     * @param processorName         the canonical processor name
     *                              written to {@code @Generated}.
     * @param componentNamingPolicy the naming policy controlling
     *                              record component wire-names.
     */
    public QueryRequestRecordGenerator(
        final QueryConfig queryConfig, final String processorName, final ComponentNamingPolicy componentNamingPolicy) {

        this.config = queryConfig;
        this.processorName = processorName;
        this.namingPolicy = componentNamingPolicy;
    }

    /**
     * Renders the typed filter-request record and writes it through the host
     * compiler, so the generator runs under either front end.
     *
     * @param  environment           the host compiler services.
     * @param  origin                the declaration the record is generated
     *                               from.
     * @throws IllegalStateException if {@link QueryConfig#enabled()} is
     *                               {@code false}.
     */
    public void write(final SourceEnvironment environment, final SourceElement origin) {

        environment.output()
            .writeSource(config.packageName() + '.' + config.filterRequestSimpleName(), renderSource(), origin);
    }

    /**
     * Renders the typed filter-request record source as a string,
     * without writing it. Exposed so unit tests can assert on the
     * emitted content without needing a {@link SourceEnvironment}.
     *
     * @return                       the generated record source.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public String renderSource() {

        if (!config.enabled()) {

            throw new IllegalStateException("QueryConfig must be enabled to generate the typed filter request");
        }
        return renderSource(buildComponents());
    }

    private String renderSource(final List<QueryRequestComponent> components) {

        final Set<String> imports = collectImports(components);
        final StringBuilder out = new StringBuilder(2_048);
        renderHeader(out, imports);
        renderRecordSignature(out, components);
        renderEmptyFactory(out, components);
        renderToFilterRequestBody(out, components);
        out.append("}\n");
        return out.toString();
    }

    private void renderEmptyFactory(final StringBuilder out, final List<QueryRequestComponent> components) {

        final String simpleName = config.filterRequestSimpleName();
        out.append("    /**\n"
            + "     * Returns an unfiltered request with every criterion unset — the identity\n"
            + "     * filter that matches every row.\n"
            + "     *\n"
            + "     * @return an all-null request selecting the full result set.\n"
            + "     */\n"
            + "    public static ")
            .append(simpleName)
            .append(" empty() {\n\n        return new ")
            .append(simpleName)
            .append('(')
            .append(renderNullArguments(components.size()))
            .append(");\n    }\n\n");
    }

    private static String renderNullArguments(final int count) {

        if (count == 0) {

            return "";
        }
        final StringBuilder out = new StringBuilder(count * 6);

        for (int index = 0; index < count; index++) {

            if (index > 0) {

                out.append(", ");
            }
            out.append("null");
        }
        return out.toString();
    }

    private void renderHeader(final StringBuilder out, final Set<String> imports) {

        out.append("package ").append(config.packageName()).append(";\n\n");

        for (final String fqn: imports) {

            out.append("import ").append(fqn).append(";\n");
        }
        out.append('\n');
    }

    private void renderRecordSignature(final StringBuilder out, final List<QueryRequestComponent> components) {

        out.append("@Generated(\"")
            .append(processorName)
            .append("\")\npublic record ")
            .append(config.filterRequestSimpleName())
            .append('(')
            .append(renderComponents(components))
            .append(") implements TypedFilterRequest {\n\n");
    }

    private void renderToFilterRequestBody(final StringBuilder out, final List<QueryRequestComponent> components) {

        out.append("    @Override\n    public FilterRequest toFilterRequest() {\n\n"
            + "        final List<FilterCriterion> criteria = new ArrayList<>();\n");
        appendCriterionEmissions(out, components);
        out.append("        return FilterRequest.of(criteria, Boolean.TRUE.equals(")
            .append(OR_FLAG_NAME)
            .append("));\n    }\n");
    }

    private Set<String> collectImports(final List<QueryRequestComponent> components) {

        final Set<String> imports = new LinkedHashSet<>();
        imports.add("java.util.ArrayList");
        imports.add("java.util.List");
        imports.add(NULLABLE_FQN);
        imports.add(GENERATED_FQN);
        imports.add(TYPED_FILTER_REQUEST_FQN);
        imports.add(FILTER_REQUEST_FQN);
        imports.add(FILTER_CRITERION_FQN);
        imports.add(OPERATOR_FQN);

        for (final QueryRequestComponent component: components) {

            collectComponentImports(component.type(), imports);
        }
        return imports;
    }

    private static void collectComponentImports(final TypeName type, final Set<String> sink) {

        if (type instanceof final ClassName className) {

            final String pkg = className.packageName();

            if (!pkg.isEmpty() && !"java.lang".equals(pkg)) {

                sink.add(pkg + '.' + className.simpleName());
            }
            return;
        }

        if (type instanceof final ParameterizedTypeName parameterized) {

            collectComponentImports(parameterized.rawType, sink);

            for (final TypeName argument: parameterized.typeArguments) {

                collectComponentImports(argument, sink);
            }
        }
    }

    private static String renderComponents(final List<QueryRequestComponent> components) {

        if (components.isEmpty()) {

            return "";
        }
        final StringBuilder out = new StringBuilder(256);
        out.append('\n');

        for (int idx = 0; idx < components.size(); idx++) {

            final QueryRequestComponent component = components.get(idx);
            out.append("        @Nullable ")
                .append(renderTypeName(component.type()))
                .append(' ')
                .append(component.name());

            if (idx < components.size() - 1) {

                out.append(',');
            }
            out.append('\n');
        }
        out.append("    ");
        return out.toString();
    }

    private static String renderTypeName(final TypeName type) {

        if (type instanceof final ClassName className) {

            return className.simpleName();
        }

        if (type instanceof final ParameterizedTypeName parameterized) {

            return renderParameterizedTypeName(parameterized);
        }
        return type.toString();
    }

    private static String renderParameterizedTypeName(final ParameterizedTypeName parameterized) {

        final StringBuilder out = new StringBuilder();
        out.append(renderTypeName(parameterized.rawType)).append('<');

        for (int idx = 0; idx < parameterized.typeArguments.size(); idx++) {

            out.append(renderTypeName(parameterized.typeArguments.get(idx)));

            if (idx < parameterized.typeArguments.size() - 1) {

                out.append(", ");
            }
        }
        out.append('>');
        return out.toString();
    }

    private List<QueryRequestComponent> buildComponents() {

        return QueryRequestComponents.of(config, namingPolicy);
    }

    private void appendCriterionEmissions(final StringBuilder out, final List<QueryRequestComponent> components) {

        for (int idx = 0; idx < components.size(); idx++) {

            appendCriterionEmission(out, components, idx);
        }
    }

    private static
        void appendCriterionEmission(final StringBuilder out, final List<QueryRequestComponent> all, final int idx) {

        final QueryRequestComponent component = all.get(idx);
        final String operator = component.operator();

        if (OR_FLAG_LABEL.equals(operator)
            || QueryOperatorShape.BETWEEN_END_LABEL.equals(operator)
            || QueryOperatorShape.NOT_BETWEEN_END_LABEL.equals(operator)) {

            return;
        }

        if (QueryOperatorShape.BETWEEN_START_LABEL.equals(operator)) {

            appendBetweenEmission(out, component, all, idx, "BETWEEN", QueryOperatorShape.BETWEEN_END_LABEL);
        } else if (QueryOperatorShape.NOT_BETWEEN_START_LABEL.equals(operator)) {

            appendBetweenEmission(out, component, all, idx, "NOT_BETWEEN", QueryOperatorShape.NOT_BETWEEN_END_LABEL);
        } else if (isNullaryOperator(operator)) {

            appendNullaryEmission(out, component);
        } else if (isVariadicListOperator(operator)) {

            appendVariadicListEmission(out, component);
        } else {

            appendUnaryEmission(out, component);
        }
    }

    private static boolean isNullaryOperator(final String operator) {

        return QueryOperatorShape.IS_NULL_LABEL.equals(operator)
            || QueryOperatorShape.IS_NOT_NULL_LABEL.equals(operator)
            || QueryOperatorShape.IS_EMPTY_LABEL.equals(operator)
            || QueryOperatorShape.IS_NOT_EMPTY_LABEL.equals(operator);
    }

    private static boolean isVariadicListOperator(final String operator) {

        return QueryOperatorShape.IN_LABEL.equals(operator)
            || QueryOperatorShape.NOT_IN_LABEL.equals(operator)
            || QueryOperatorShape.CONTAINS_ALL_LABEL.equals(operator);
    }

    private static void appendBetweenEmission(
        final StringBuilder out, final QueryRequestComponent startComponent, final List<QueryRequestComponent> all,
        final int startIdx, final String operatorEmittedName, final String expectedEndLabel) {

        if (startIdx + 1 >= all.size()) {

            return;
        }
        final QueryRequestComponent endComponent = all.get(startIdx + 1);

        if (!expectedEndLabel.equals(endComponent.operator())) {

            return;
        }
        final String startName = startComponent.name();
        final String endName = endComponent.name();
        out.append(IF_GUARD)
            .append(startName)
            .append(" != null && ")
            .append(endName)
            .append(UNARY_NULL_TAIL)
            .append(CRITERION_OF_LEADIN)
            .append(startComponent.dottedPath())
            .append(OPERATOR_FRAGMENT)
            .append(operatorEmittedName)
            .append(", ")
            .append(startName)
            .append(", ")
            .append(endName)
            .append(CRITERION_CLOSE_BLOCK);
    }

    private static void appendVariadicListEmission(final StringBuilder out, final QueryRequestComponent component) {

        final String name = component.name();
        out.append(IF_GUARD)
            .append(name)
            .append(" != null && !")
            .append(name)
            .append(".isEmpty()) {\n")
            .append(CRITERION_IN_LEADIN)
            .append(component.dottedPath())
            .append(OPERATOR_FRAGMENT)
            .append(component.operator())
            .append(", List.copyOf(")
            .append(name)
            .append(")));\n        }\n");
    }

    private static void appendNullaryEmission(final StringBuilder out, final QueryRequestComponent component) {

        out.append(IF_GUARD)
            .append("Boolean.TRUE.equals(")
            .append(component.name())
            .append(")) {\n")
            .append(CRITERION_OF_LEADIN)
            .append(component.dottedPath())
            .append(OPERATOR_FRAGMENT)
            .append(component.operator())
            .append(CRITERION_CLOSE_BLOCK);
    }

    private static void appendUnaryEmission(final StringBuilder out, final QueryRequestComponent component) {

        final String name = component.name();
        out.append(IF_GUARD)
            .append(name)
            .append(UNARY_NULL_TAIL)
            .append(CRITERION_OF_LEADIN)
            .append(component.dottedPath())
            .append(OPERATOR_FRAGMENT)
            .append(component.operator())
            .append(", ")
            .append(name)
            .append(CRITERION_CLOSE_BLOCK);
    }
}
