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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.PropertyOperatorCategoriser;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlQuerySurface;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SeedVariation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.UniqueSeedFields;

/**
 * Emits the {@code FTGraphQlFilterTest} accessors on a generated
 * {@code {Entity}GraphQlFT} whose list query takes a filter.
 *
 * <p>
 * The suite narrows on a plain {@code String} field exposing {@code EQ} —
 * the same anchor the REST filter suite is built around — and seeds its
 * rows through the entity's own create mutation, so it drives nothing but
 * the GraphQL transport. It therefore applies only when such a row can be
 * written (see {@link GraphQlSeedSupport}). The {@code FTGraphQlCountTest}
 * suite, which seeds through the same anchor, is mixed in exactly when the
 * schema publishes the count, which is when the REST suite asserts its
 * filtered {@code /count}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntityGraphQlFunctionalTestEmitter
 * @since  0.9.0
 */
final class GraphQlFilterAccessMethods {

    /** The {@code java.lang.String} type the anchor field must have. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    /** The seed-input accessor's parameter: the anchor field's value. */
    private static final String ANCHOR_VALUE = "value";

    /** The suite's count of the rows it has seeded. */
    private static final String SEEDED_ROWS = "seededRows";

    /** The index of the row being seeded. */
    private static final String ROW = "row";

    private GraphQlFilterAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the filter suite applies to the entity.
     *
     * @param  surface      the entity's GraphQL surface.
     * @param  querySurface the filter and count the surface publishes.
     * @return              {@code true} when the suite is mixed in.
     */
    static boolean applies(final GraphQlSurface surface, final GraphQlQuerySurface querySurface) {

        return querySurface.filterable()
            && GraphQlSeedSupport.creatable(surface)
            && plan(surface, querySurface) != null;
    }

    /**
     * Adds the suite's accessors and the per-operator suites the anchor field exposes to the builder.
     *
     * @param typeBuilder  the generated suite.
     * @param surface      the entity's GraphQL surface.
     * @param querySurface the filter and count the surface publishes.
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final GraphQlSurface surface, final GraphQlQuerySurface querySurface) {

        final FilterPlan plan = Objects.requireNonNull(plan(surface, querySurface), "filter plan");
        typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_FILTER_TEST)
            .addMethod(GraphQlSeedSupport.stringGetter("getFilterField", plan.field()))
            .addMethod(MethodSpec.methodBuilder("graphQlSeedInput")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(String.class)
                .addParameter(String.class, ANCHOR_VALUE, Modifier.FINAL)
                .addCode(plan.input())
                .build());

        if (plan.varied()) {

            typeBuilder.addField(FieldSpec.builder(int.class, SEEDED_ROWS, Modifier.PRIVATE).build());
        }

        // The count suite seeds and filters through the same anchor, so it rides on this suite's plan; it is
        // mixed in only when the schema publishes the count, which is when the REST suite asserts /count.
        if (querySurface.counted()) {

            typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_COUNT_TEST)
                .addMethod(GraphQlSeedSupport.stringGetter("getCountFieldName", querySurface.countFieldName()));
        }
        addOperatorSuites(typeBuilder, plan);
    }

    private static void addOperatorSuites(final TypeSpec.Builder typeBuilder, final FilterPlan plan) {

        final boolean startsWith = plan.operators().contains(PropertyOperatorCategoriser.STARTS_WITH);

        if (startsWith) {

            typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_STARTS_WITH_TEST);
        }

        if (startsWith && plan.operators().contains(PropertyOperatorCategoriser.NEQ)) {

            typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_FILTER_NEQ_TEST);
        }

        if (plan.operators().contains(PropertyOperatorCategoriser.IN)) {

            typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_FILTER_IN_TEST);
        }

        if (plan.operators().contains(PropertyOperatorCategoriser.I_CONTAINS)) {

            typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_INSENSITIVE_TEST);
        }
    }

    private static @Nullable FilterPlan plan(final GraphQlSurface surface, final GraphQlQuerySurface querySurface) {

        final String field = anchorField(surface, querySurface);

        if (field == null) {

            return null;
        }
        return seedInput(surface, field, operatorsOf(querySurface, field));
    }

    private static @Nullable String anchorField(final GraphQlSurface surface, final GraphQlQuerySurface querySurface) {

        final Set<String> scalars = new HashSet<>();

        for (final PropertyDescriptor property: surface.scalarProperties()) {

            scalars.add(property.fieldName());
        }

        for (final QueryRequestComponent component: querySurface.fields()) {

            if (PropertyOperatorCategoriser.EQ.equals(component.operator())
                && STRING_TYPE.equals(component.type())
                && scalars.contains(component.dottedPath())) {

                return component.dottedPath();
            }
        }
        return null;
    }

    private static Set<String> operatorsOf(final GraphQlQuerySurface querySurface, final String field) {

        final Set<String> operators = new HashSet<>();

        for (final QueryRequestComponent component: querySurface.fields()) {

            if (field.equals(component.dottedPath())) {

                operators.add(component.operator());
            }
        }
        return operators;
    }

    /**
     * Writes the create mutation's input literal around the anchor field's
     * value, giving every other required field its sampled value.
     *
     * @param  surface   the entity's GraphQL surface.
     * @param  field     the anchor field.
     * @param  operators the operators the anchor field exposes.
     * @return           the plan, or {@code null} when a required field
     *                   has no sample value.
     */
    private static @Nullable
        FilterPlan seedInput(final GraphQlSurface surface, final String field, final Set<String> operators) {

        final Map<String, SeedVariation> varied = new LinkedHashMap<>();
        UniqueSeedFields.of(surface.metadata()).forEach(variation -> varied.put(variation.fieldName(), variation));
        final List<CodeBlock> expressions = new ArrayList<>(List.of(CodeBlock.of("$N", ANCHOR_VALUE)));
        final List<String> fields = new ArrayList<>();
        fields.add(field + GraphQlSeedSupport.NAME_SEPARATOR + '"' + SeedRows.marker(0) + '"');

        for (final PropertyDescriptor property: surface.scalarProperties()) {

            if (field.equals(property.fieldName()) || property.isNullable()) {

                continue;
            }
            final SeedVariation variation = varied.get(property.fieldName());
            final String value;

            if (variation == null) {

                value = GraphQlSeedSupport.sample(surface, property);
            } else {

                value = SeedRows.marker(expressions.size());
                expressions.add(variation.json(ROW));
            }

            if (value == null) {

                return null;
            }
            fields.add(property.fieldName() + GraphQlSeedSupport.NAME_SEPARATOR + value);
        }
        // Every row the suite seeds is a row of its own: the anchor value differs by the scenario, and every other
        // unique field by the count of rows seeded so far.
        final CodeBlock.Builder input = CodeBlock.builder();
        final boolean variesRows = expressions.size() > 1;

        if (variesRows) {

            input.addStatement("final int $N = $N++", ROW, SEEDED_ROWS);
        }
        input.addStatement("return $L",
            SeedRows.joined("{ " + String.join(GraphQlSeedSupport.FIELD_SEPARATOR, fields) + " }", expressions));
        return new FilterPlan(field, operators, input.build(), variesRows);
    }

    /**
     * The anchor field the suite narrows on and how a row is seeded.
     *
     * @param field     the anchor field.
     * @param operators the operators the anchor field exposes.
     * @param input     the body of the seed-input accessor.
     * @param varied    whether the accessor counts the rows it seeds.
     */
    private record FilterPlan(String field, Set<String> operators, CodeBlock input, boolean varied) {

        /**
         * Defensively copies the operators.
         *
         * @param field     the anchor field.
         * @param operators the operators the anchor field exposes.
         * @param input     the body of the seed-input accessor.
         * @param varied    whether the accessor counts the rows it seeds.
         */
        FilterPlan {

            operators = Set.copyOf(operators);
        }
    }
}
