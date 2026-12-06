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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the {@code FTCountQueryStatisticsTest} template-method override
 * on a generated {@code {Entity}FT} for an entity that opts into
 * {@code @Queryable(count = true)}.
 *
 * <p>
 * The generated {@code seedCountRows()} persists a fixed number of rows
 * through a cold {@code EntityManager} (or the generated repository when
 * a save surface exists) and returns the count; the mixin asserts
 * {@code GET {basePath}/count} returns that value in a single prepared
 * statement.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CountAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** Number of rows the seed persists. */
    private static final int SEED_ROW_COUNT = 3;

    /** Codegen literal opening the seed loop. */
    private static final String SEED_LOOP_OPEN = "for (int i = 0; i < $L; i++)";

    /** The seeding loop's counter, which business-key values vary by. */
    private static final String SEED_LOOP_VARIABLE = "i";

    /** Codegen literal opening a JPA try-with-resources EntityManager block. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Codegen literal beginning a JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Codegen literal committing a JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    private CountAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the count-statistics suite should be mixed in: the
     * entity exposes the {@code GET /count} endpoint via
     * {@code @Queryable(count = true)} and is stored through JPA, whose
     * statistics the suite reads.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        // The suite counts prepared statements through Hibernate's statistics; a store with no Hibernate
        // session (R2DBC, jOOQ, JDBC) cannot answer that.
        return flags.queries().hasCount() && metadata.adapterPlan().hasJpaOutput();
    }

    /**
     * Adds the count-seed template-method override to the builder when
     * the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (applies(metadata, flags)) {

            typeBuilder.addMethod(seedCountRowsMethod(metadata, flags));
        }
    }

    private static MethodSpec seedCountRowsMethod(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final String simpleName = metadata.entitySimpleName();
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), simpleName + BUILDER_SUFFIX);
        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("seedCountRows").addModifiers(Modifier.PUBLIC).returns(long.class);

        final CodeBlock seedRow = SeedRows.entity(builderType, simpleName, CodeBlock.of("$N", SEED_LOOP_VARIABLE));

        if (flags.writes().hasSave()) {

            method.beginControlFlow(SEED_LOOP_OPEN, SEED_ROW_COUNT)
                .addStatement("$N.save($L)", repositoryFieldName(simpleName), seedRow)
                .endControlFlow();
        } else {

            method.beginControlFlow(EM_OPEN)
                .addStatement(EM_TX_BEGIN)
                .beginControlFlow(SEED_LOOP_OPEN, SEED_ROW_COUNT)
                .addStatement("em.persist($L)", seedRow)
                .endControlFlow()
                .addStatement(EM_TX_COMMIT)
                .endControlFlow();
        }
        return method.addStatement("return $LL", SEED_ROW_COUNT).build();
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }
}
