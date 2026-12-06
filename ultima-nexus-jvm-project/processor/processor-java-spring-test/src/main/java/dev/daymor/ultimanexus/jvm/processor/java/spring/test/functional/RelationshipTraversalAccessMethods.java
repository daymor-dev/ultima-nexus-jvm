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
import java.util.Objects;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.CamelCaseComponentNamingPolicy;
import dev.daymor.ultimanexus.jvm.processor.common.querying.ComponentNamingPolicy;
import dev.daymor.ultimanexus.jvm.processor.common.querying.PropertyOperatorCategoriser;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTRelationshipTraversalTest} template-method
 * overrides on a generated {@code {Entity}FT} for an entity that
 * exposes a filterable leaf reached through a relationship
 * ({@code @Filter(traversable = true)} on the relationship component).
 *
 * <p>
 * The generated {@code seedTraversalDataset()} persists the related
 * targets carrying the chosen leaf values and the owners pointing at
 * them; {@code traversalScenario()} returns the camelCase-flattened
 * wire components ({@code companyNameEq}, {@code tagsLabelStartsWith},
 * ...) the framework registers for the dotted path. The seed graph
 * differs by shape: a one-hop singular traversal sets the relationship
 * to a single target, a collection-element traversal sets it to a set
 * of targets — and gives one owner two matching elements so the
 * {@code EXISTS}-subquery no-duplicate contract is exercised.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RelationshipTraversalAccessMethods {

    /** Traversed-leaf value the two matching owners share. */
    static final String MATCH_VALUE = "Traversalmatch";

    /** Distinct traversed-leaf value the third owner carries. */
    static final String OTHER_VALUE = "Other";

    /** The accessor naming the path that counts the owners a page answers. */
    static final String MATCHED_OWNERS_PATH = "matchedOwnersPath";

    /** Naming policy producing the camelCase-flattened wire component names. */
    private static final ComponentNamingPolicy NAMING = new CamelCaseComponentNamingPolicy();

    /** The path counting the owners of a HAL page, whose content is embedded under the resource's name. */
    private static final String HAL_TOTAL_PATH = "$.page.totalElements";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** Prefix the match value starts with (the {@code StartsWith} anchor). */
    private static final String PREFIX_VALUE = "Traversal";

    /** Number of owners matching {@link #MATCH_VALUE}. */
    private static final int MATCH_COUNT = 2;

    /** Number of owners matching {@link #OTHER_VALUE}. */
    private static final int OTHER_COUNT = 1;

    /** Codegen literal opening a JPA try-with-resources EntityManager block. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Codegen literal beginning a JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Codegen literal committing a JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    /** The {@code java.lang.String} type name — leaf eligibility check. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    private RelationshipTraversalAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the relationship-traversal suite should be mixed
     * in: the entity exposes a filterable {@code String} leaf reached
     * through a relationship and curated with at least the {@code EQ}
     * and {@code STARTS_WITH} operators.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the resolved surface flags
     * @param  queryConfig the resolved query block
     * @param  relations   the related entities' seed recipes
     * @return             {@code true} when the suite applies
     */
    static boolean applies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig,
        final RelationPlans relations) {

        if (!FtRelationSeeding.seedable(metadata) || !flags.queries().hasFilterable() || !flags.reads().hasFindAll()) {

            return false;
        }
        final TraversalPlan plan = resolvePlan(metadata, queryConfig, relations);
        return plan != null && (metadata.adapterPlan().hasJpaOutput() || plan.seedsBesideTheRow());
    }

    /**
     * Adds the relationship-traversal template-method overrides to the
     * builder when the suite applies; otherwise leaves the builder
     * untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param queryConfig the resolved query block
     * @param relations   the related entities' seed recipes
     * @param store       the store the rows are written into
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final RelationPlans relations, final FtStoreSeeding.Store store) {

        if (!applies(metadata, flags, queryConfig, relations)) {

            return;
        }
        final TraversalPlan plan = Objects.requireNonNull(resolvePlan(metadata, queryConfig, relations));
        typeBuilder.addMethod(seedDatasetMethod(plan, store));
        typeBuilder.addMethod(scenarioMethod(plan));

        typeBuilder.addMethods(matchedOwnersPathOverride(flags.behaviour().isHateoasEnabled()));
    }

    /**
     * Returns the override naming where a page counts the owners it answers, which only a HAL page moves.
     *
     * {@snippet :
     *
     * typeBuilder.addMethods(RelationshipTraversalAccessMethods.matchedOwnersPathOverride(true));
     * }
     *
     * @param  hateoas whether the entity's pages are HAL pages.
     * @return         the override, none for a raw page, whose content length the suite already reads.
     */
    static List<MethodSpec> matchedOwnersPathOverride(final boolean hateoas) {

        if (!hateoas) {

            return List.of();
        }
        return List.of(MethodSpec.methodBuilder(MATCHED_OWNERS_PATH)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", HAL_TOTAL_PATH)
            .build());
    }

    /**
     * Returns whether the no-duplicate suite should be mixed in: the traversal suite applies and it reaches a
     * leaf inside a relationship collection (or an inverse side), where several elements of one owner can match.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the resolved surface flags
     * @param  queryConfig the resolved query block
     * @param  relations   the related entities' seed recipes
     * @return             {@code true} when the suite applies
     */
    static boolean collectionElementApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig,
        final RelationPlans relations) {

        if (!applies(metadata, flags, queryConfig, relations)) {

            return false;
        }
        final TraversalPlan plan = resolvePlan(metadata, queryConfig, relations);
        return plan != null && (plan.collection() || plan.inverse());
    }

    private static MethodSpec seedDatasetMethod(final TraversalPlan plan, final FtStoreSeeding.Store store) {

        if (store.kind() != FtStoreSeeding.Kind.JPA) {

            return RelationalTraversalSeed.method(plan, store);
        }

        final MethodSpec.Builder method = MethodSpec.methodBuilder("seedTraversalDataset")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .beginControlFlow(EM_OPEN)
            .addStatement(EM_TX_BEGIN);

        if (plan.inverse()) {

            JpaTraversalSeed.inverse(method, plan);
        } else if (plan.collection()) {

            JpaTraversalSeed.collection(method, plan);
        } else {

            JpaTraversalSeed.singular(method, plan);
        }
        method.addStatement(EM_TX_COMMIT).endControlFlow();
        return method.build();
    }

    private static MethodSpec scenarioMethod(final TraversalPlan plan) {

        final String componentBase = NAMING.componentName(plan.dottedPath(), "");
        return MethodSpec.methodBuilder("traversalScenario")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.FT_TRAVERSAL_SCENARIO)
            .addStatement("return new $T($S, $S, $S, $S, $L, $L)", SpringTestClassNames.FT_TRAVERSAL_SCENARIO,
                componentBase, MATCH_VALUE, PREFIX_VALUE, OTHER_VALUE, MATCH_COUNT, OTHER_COUNT)
            .build();
    }

    // The scenario seeds two related rows sharing the leaf value, which a leaf the related entity varies per row for a
    // unique rule cannot do: such a leaf is never the traversed one.
    private static @Nullable TraversalPlan resolvePlan(
        final EntityMetadata metadata, final QueryConfig queryConfig, final RelationPlans relations) {

        for (final QueryableProperty property: queryConfig.properties()) {

            if (relations.distinctLeaves().contains(property.dottedPath())) {

                continue;
            }

            final TraversalPlan plan = planFor(metadata, property);

            if (plan != null) {

                return plan;
            }
        }
        return null;
    }

    private static @Nullable TraversalPlan planFor(final EntityMetadata metadata, final QueryableProperty property) {

        if (!isTraversableStringLeaf(property)) {

            return null;
        }
        final String dottedPath = property.dottedPath();
        final int firstDot = dottedPath.indexOf('.');
        final String relationshipField = dottedPath.substring(0, firstDot);
        final String leafField = dottedPath.substring(firstDot + 1);
        final PropertyDescriptor relationshipProperty = relationshipNamed(metadata, relationshipField);
        final boolean inverse = property.shapeKind() == QueryableProperty.ShapeKind.INVERSE_RELATION;

        if (relationshipProperty == null || inverse && relationshipProperty.relationship().mappedBy().isEmpty()) {

            return null;
        }
        final RelationshipDescriptor relationship = relationshipProperty.relationship();
        final ClassName target = relationship.targetSourceType();
        final ClassName targetBuilder = ClassName.get(target.packageName(), target.simpleName() + BUILDER_SUFFIX);
        final ClassName ownerBuilder
            = ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + BUILDER_SUFFIX);
        return new TraversalPlan(dottedPath, relationshipField, leafField, ownerBuilder, metadata.entitySimpleName(),
            targetBuilder, target.simpleName(), property.shapeKind() == QueryableProperty.ShapeKind.COLLECTION_ELEMENT,
            inverse, relationship.mappedBy(), metadata, relationshipProperty);
    }

    private static boolean isTraversableStringLeaf(final QueryableProperty property) {

        final String dottedPath = property.dottedPath();
        final int firstDot = dottedPath.indexOf('.');
        final boolean singleHop = firstDot >= 0 && dottedPath.indexOf('.', firstDot + 1) < 0;
        final boolean traversalShape = property.shapeKind() == QueryableProperty.ShapeKind.SCALAR
            || property.shapeKind() == QueryableProperty.ShapeKind.COLLECTION_ELEMENT
            || property.shapeKind() == QueryableProperty.ShapeKind.INVERSE_RELATION;
        return singleHop
            && traversalShape
            && STRING_TYPE.equals(property.javaType())
            && property.operators().contains(PropertyOperatorCategoriser.EQ)
            && property.operators().contains(PropertyOperatorCategoriser.STARTS_WITH);
    }

    private static @Nullable
        PropertyDescriptor relationshipNamed(final EntityMetadata metadata, final String fieldName) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.fieldName().equals(fieldName) && property.relationship() != null) {

                return property;
            }
        }
        return null;
    }

    /**
     * The resolved traversal: the dotted path, the owner relationship
     * field, the leaf field on the target, the owner / target builders
     * and simple names, and whether the leaf is reached through a
     * collection.
     *
     * @param dottedPath        the dotted property path (for example
     *                          {@code company.name}).
     * @param relationshipField the owner's relationship field name.
     * @param leafField         the leaf field on the target.
     * @param ownerBuilder      the owner's test-data builder.
     * @param ownerSimpleName   the owner's simple name.
     * @param targetBuilder     the target's test-data builder.
     * @param targetSimpleName  the target's simple name.
     * @param collection        whether the leaf is a collection element.
     * @param inverse           whether the leaf is reached through an
     *                          inverse relationship (the target side
     *                          declares the owning {@code @ManyToOne}).
     * @param mappedByField     the target-side field pointing back at the
     *                          owner, used to seed an inverse dataset
     *                          ({@code @OneToMany(mappedBy = ...)}); empty
     *                          for a non-inverse plan.
     * @param metadata          the owner's metadata.
     * @param property          the owner's relationship property.
     */
    @SuppressWarnings("checkstyle:RecordComponentNumber")
    record TraversalPlan(
        String dottedPath, String relationshipField, String leafField, ClassName ownerBuilder, String ownerSimpleName,
        ClassName targetBuilder, String targetSimpleName, boolean collection, boolean inverse, String mappedByField,
        EntityMetadata metadata, PropertyDescriptor property) {

        RelationshipDescriptor relationship() {

            return property.relationship();
        }

        // A to-one, a many-to-many and an inverse collection each have a key or a join row the suite can write
        // beside the owner; any other collection is stored in a way only an ORM graph writes.
        boolean seedsBesideTheRow() {

            final RelationshipDescriptor relationship = relationship();

            if (inverse || relationship.type() == RelationshipDescriptor.Type.ONE_TO_MANY) {

                return !relationship.mappedBy().isEmpty();
            }
            return relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY || relationship.isToOne();
        }
    }
}
