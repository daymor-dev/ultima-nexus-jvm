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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTNamedProjectionsTest} template-method overrides on
 * a generated {@code {Entity}FT} for an entity declaring
 * {@code @Queryable(projections = {...})}.
 *
 * <p>
 * The generated {@code seedProjectionRow()} persists one row and returns
 * its id as a path segment; {@code projectionScenarios()} returns one
 * {@code ProjectionScenario} per declared projection, carrying the two
 * REST path segments and the ordered component names the resolver read
 * from the projection records.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ProjectionAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** Codegen statement returning the seeded entity's id. */
    private static final String RETURN_ENTITY_ID = "return entity.getId().toString()";

    /** Codegen literal opening a JPA try-with-resources EntityManager block. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Codegen literal beginning a JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Codegen literal committing a JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    private ProjectionAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the named-projection suite should be mixed in.
     *
     * @param  plan the resolved projections plan, or {@code null}
     * @return      {@code true} when the suite applies
     */
    static boolean applies(@Nullable final ProjectionsPlan plan) {

        return plan != null && !plan.projections().isEmpty();
    }

    /**
     * Returns whether the suite also asserts the statement count of a projected read, which Hibernate's statistics
     * answer: only an entity persisted through JPA has a session to observe.
     *
     * {@snippet :
     *
     * boolean counted = ProjectionAccessMethods.countsStatements(metadata, plan);
     * }
     *
     * @param  metadata the entity metadata
     * @param  plan     the resolved projections plan, or {@code null} when the entity declares none
     * @return          {@code true} when the statement-count suite applies
     */
    static boolean countsStatements(final EntityMetadata metadata, @Nullable final ProjectionsPlan plan) {

        return applies(plan) && metadata.adapterPlan().hasJpaOutput();
    }

    /**
     * Adds the named-projection template-method overrides to the builder
     * when the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved projections plan, or {@code null}
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        @Nullable final ProjectionsPlan plan) {

        if (!applies(plan)) {

            return;
        }
        typeBuilder.addMethod(seedProjectionRowMethod(metadata, flags));
        typeBuilder.addMethod(projectionScenariosMethod(plan));
    }

    private static
        MethodSpec seedProjectionRowMethod(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final String simpleName = metadata.entitySimpleName();
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), simpleName + BUILDER_SUFFIX);
        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("seedProjectionRow").addModifiers(Modifier.PUBLIC).returns(String.class);

        if (metadata.adapterPlan().seededOverHttp() && flags.writes().hasSave()) {

            return ReactiveSeeds.postAndReadIdPath(method);
        }

        if (metadata.adapterPlan().seededOverHttp()) {

            // A reactive entity that serves no create is seeded straight into its table, over the template the
            // suite already truncates with, carrying the id the generated save would have assigned.
            method
                .addStatement(
                    "final var entity = $T.requireNonNull(r2dbcTemplate.insert($T.a$L().toBuilder().id($T"
                        + ".randomUUID()).build()).block())",
                    SpringTestClassNames.OBJECTS, builderType, simpleName, SpringTestClassNames.UUID)
                .addStatement(RETURN_ENTITY_ID);
        } else if (flags.writes().hasSave()) {

            method.addStatement("return $N.save($T.a$L()).getId().toString()", repositoryFieldName(simpleName),
                builderType, simpleName);
        } else {

            method.beginControlFlow(EM_OPEN)
                .addStatement(EM_TX_BEGIN)
                .addStatement("final var entity = $T.a$L()", builderType, simpleName)
                .addStatement("em.persist(entity)")
                .addStatement(EM_TX_COMMIT)
                .addStatement(RETURN_ENTITY_ID)
                .endControlFlow();
        }
        return method.build();
    }

    private static MethodSpec projectionScenariosMethod(final ProjectionsPlan plan) {

        final TypeName returnType
            = ParameterizedTypeName.get(ClassName.get(List.class), SpringTestClassNames.FT_PROJECTION_SCENARIO);
        final CodeBlock.Builder list = CodeBlock.builder().add("return $T.of(", List.class);
        boolean first = true;

        for (final ProjectionsPlan.Projection projection: plan.projections()) {

            if (!first) {

                list.add(", ");
            }
            list.add("new $T($S, $S, $L)", SpringTestClassNames.FT_PROJECTION_SCENARIO, projection.byIdSegment(),
                projection.collectionSegment(), componentsLiteral(projection.components()));
            first = false;
        }
        list.add(")");
        return MethodSpec.methodBuilder("projectionScenarios")
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(list.build())
            .build();
    }

    private static CodeBlock componentsLiteral(final List<String> components) {

        final CodeBlock.Builder of = CodeBlock.builder().add("$T.of(", List.class);
        boolean first = true;

        for (final String component: components) {

            if (!first) {

                of.add(", ");
            }
            of.add("$S", component);
            first = false;
        }
        return of.add(")").build();
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }
}
