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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the {@code FTExpandTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity that opts into querying
 * and exposes a to-one relationship.
 *
 * <p>
 * The generated {@code seedExpandableRows()} persists a fixed number of
 * rows and returns the count; {@code expandableRelationship()} returns
 * the first to-one relationship name, which the mixin expands via
 * {@code ?expand=<name>} and asserts is fetched in a single prepared
 * statement.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ExpandAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** Number of rows the seed persists. */
    private static final int SEED_ROW_COUNT = 3;

    /** Codegen literal opening the seed loop. */
    private static final String SEED_LOOP_OPEN = "for (int i = 0; i < $L; i++)";

    /** Codegen literal opening a JPA try-with-resources EntityManager block. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Codegen literal beginning a JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Codegen literal committing a JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    private ExpandAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the expand suite should be mixed in: querying is
     * enabled (so the fetch-plan resolver honours {@code ?expand=}), the
     * page endpoint exists, and the entity exposes a to-one relationship
     * to expand.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        // The suite proves the expanded page costs one prepared statement, which it reads from
        // Hibernate's statement inspector. A store with no Hibernate session cannot answer that.
        return flags.queries().hasQuerySurface()
            && flags.reads().hasFindAll()
            && metadata.adapterPlan().hasJpaOutput()
            && toOneRelationship(metadata) != null;
    }

    /**
     * Adds the expand template-method overrides to the builder when the
     * suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        typeBuilder.addMethod(seedExpandableRowsMethod(metadata, flags));
        typeBuilder.addMethod(expandableRelationshipMethod(metadata));
    }

    private static
        MethodSpec seedExpandableRowsMethod(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final String simpleName = metadata.entitySimpleName();
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), simpleName + BUILDER_SUFFIX);
        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("seedExpandableRows").addModifiers(Modifier.PUBLIC).returns(long.class);
        final CodeBlock row = SeedRows.entity(builderType, simpleName, CodeBlock.of("i"));

        if (flags.writes().hasSave()) {

            method.beginControlFlow(SEED_LOOP_OPEN, SEED_ROW_COUNT)
                .addStatement("$N.save($L)", repositoryFieldName(simpleName), row)
                .endControlFlow();
        } else {

            method.beginControlFlow(EM_OPEN)
                .addStatement(EM_TX_BEGIN)
                .beginControlFlow(SEED_LOOP_OPEN, SEED_ROW_COUNT)
                .addStatement("em.persist($L)", row)
                .endControlFlow()
                .addStatement(EM_TX_COMMIT)
                .endControlFlow();
        }
        return method.addStatement("return $LL", SEED_ROW_COUNT).build();
    }

    private static MethodSpec expandableRelationshipMethod(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder("expandableRelationship")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", toOneRelationship(metadata))
            .build();
    }

    private static @Nullable String toOneRelationship(final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null && relationship.isToOne()) {

                return property.fieldName();
            }
        }
        return null;
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }
}
