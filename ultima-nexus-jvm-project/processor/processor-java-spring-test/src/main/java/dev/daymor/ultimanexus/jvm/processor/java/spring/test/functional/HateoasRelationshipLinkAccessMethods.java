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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTHateoasRelationshipLinksTest} template-method
 * overrides on a generated {@code {Entity}FT} for a
 * {@code @Queryable(hateoas = true)} entity that carries a singular
 * {@code @Relationship} whose link surface advertises a
 * {@code _links.<rel>} entry on the HAL body.
 *
 * <p>
 * The generated {@code seedOwnerWithRelationship()} persists a target
 * row through the related entity's {@code TestDataBuilder}, then
 * persists an owner that references it; {@code
 * seedOwnerWithoutRelationshipReturningIdPath()} persists an owner that
 * leaves the relationship null. {@code relationshipLinkRel()} returns
 * the relationship field name (the rel the link builder advertises) and
 * {@code relationshipLinkHrefFragment()} returns the target collection
 * path fragment the href must contain.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HateoasRelationshipLinkAccessMethods {

    /** The call to an entity's test-data builder factory. */
    private static final String BUILDER_CALL = "$T.a$L()";

    /** The local holding the seeded target. */
    private static final String TARGET_LOCAL = "target";

    /** The local holding the seeded owner. */
    private static final String OWNER_LOCAL = "owner";

    /** Returns the seeded ids. */
    private static final String RETURN_SEED = "return new $T(owner.getId().toString(), target.getId().toString())";

    /** Returns the seeded owner's id. */
    private static final String RETURN_OWNER_ID = "return owner.getId().toString()";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** Codegen literal opening a JPA try-with-resources EntityManager block. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Codegen literal beginning a JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Codegen literal committing a JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    /** Codegen literal persisting the owner. */
    private static final String PERSIST_OWNER = "em.persist(owner)";

    private HateoasRelationshipLinkAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the HATEOAS relationship-link suite should be
     * mixed in: the entity is kept by a relational store and HATEOAS-enabled with a
     * single-resource read, the HATEOAS starter is on the classpath, and a
     * singular {@code @Relationship} link plan resolved (its target is
     * seedable through a generated test-data builder).
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved relationship-link plan, or {@code null}
     * @return          {@code true} when the suite applies
     */
    static boolean applies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final @Nullable HateoasRelationshipLinkPlan plan) {

        return FtRelationSeeding.seedable(metadata)
            && flags.behaviour().isHateoasEnabled()
            && flags.classpath().hateoas()
            && flags.reads().hasFindById()
            && plan != null;
    }

    /**
     * Adds the HATEOAS relationship-link template-method overrides to
     * the builder when the suite applies; otherwise leaves the builder
     * untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved relationship-link plan, or {@code null}
     * @param store       the store the rows are written into
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final @Nullable HateoasRelationshipLinkPlan plan, final FtStoreSeeding.Store store) {

        if (!applies(metadata, flags, plan) || plan == null) {

            return;
        }
        typeBuilder.addMethod(seedWithRelationshipMethod(metadata, plan, store));
        typeBuilder.addMethod(seedWithoutRelationshipMethod(metadata, store));
        typeBuilder.addMethod(stringConstantMethod("relationshipLinkRel", plan.relationshipField()));
        typeBuilder.addMethod(stringConstantMethod("relationshipLinkHrefFragment", plan.hrefFragment()));
    }

    private static MethodSpec seedWithRelationshipMethod(
        final EntityMetadata metadata, final HateoasRelationshipLinkPlan plan, final FtStoreSeeding.Store store) {

        final ClassName targetSource = plan.targetSourceType();
        final ClassName targetBuilder
            = ClassName.get(targetSource.packageName(), targetSource.simpleName() + BUILDER_SUFFIX);
        final ClassName ownerBuilder = ownerBuilder(metadata);
        final MethodSpec.Builder method = MethodSpec.methodBuilder("seedOwnerWithRelationship")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.FT_HATEOAS_RELATIONSHIP_LINK_SEED);

        if (store.kind() == FtStoreSeeding.Kind.JPA) {

            method.beginControlFlow(EM_OPEN)
                .addStatement(EM_TX_BEGIN)
                .addStatement("final var target = $T.a$L()", targetBuilder, targetSource.simpleName())
                .addStatement("em.persist(target)")
                .addStatement("final var owner = $T.a$L().toBuilder().$N(target).build()", ownerBuilder,
                    metadata.entitySimpleName(), plan.relationshipField())
                .addStatement(PERSIST_OWNER)
                .addStatement(EM_TX_COMMIT)
                .addStatement(RETURN_SEED, SpringTestClassNames.FT_HATEOAS_RELATIONSHIP_LINK_SEED)
                .endControlFlow();
            return method.build();
        }
        final PropertyDescriptor reference = metadata.properties()
            .stream()
            .filter(property -> property.fieldName().equals(plan.relationshipField()))
            .findFirst()
            .orElseThrow();
        FtStoreSeeding.storeAs(method, store, TARGET_LOCAL, FtStoreSeeding.Row.target(reference.relationship(),
            CodeBlock.of(BUILDER_CALL, targetBuilder, targetSource.simpleName())));
        FtStoreSeeding.storeAs(method, store, OWNER_LOCAL, FtRelationSeeding.referencing(store, metadata, reference,
            CodeBlock.of(BUILDER_CALL, ownerBuilder, metadata.entitySimpleName()), TARGET_LOCAL));
        return method.addStatement(RETURN_SEED, SpringTestClassNames.FT_HATEOAS_RELATIONSHIP_LINK_SEED).build();
    }

    private static
        MethodSpec seedWithoutRelationshipMethod(final EntityMetadata metadata, final FtStoreSeeding.Store store) {

        final ClassName ownerBuilder = ownerBuilder(metadata);
        final MethodSpec.Builder method = MethodSpec.methodBuilder("seedOwnerWithoutRelationshipReturningIdPath")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class);

        if (store.kind() == FtStoreSeeding.Kind.JPA) {

            return method.beginControlFlow(EM_OPEN)
                .addStatement(EM_TX_BEGIN)
                .addStatement("final var owner = $T.a$L()", ownerBuilder, metadata.entitySimpleName())
                .addStatement(PERSIST_OWNER)
                .addStatement(EM_TX_COMMIT)
                .addStatement(RETURN_OWNER_ID)
                .endControlFlow()
                .build();
        }
        FtStoreSeeding.storeAs(method, store, OWNER_LOCAL,
            FtStoreSeeding.Row.of(metadata, CodeBlock.of(BUILDER_CALL, ownerBuilder, metadata.entitySimpleName())));
        return method.addStatement(RETURN_OWNER_ID).build();
    }

    private static ClassName ownerBuilder(final EntityMetadata metadata) {

        return ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + BUILDER_SUFFIX);
    }

    private static MethodSpec stringConstantMethod(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }
}
