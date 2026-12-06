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

import java.util.Objects;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the {@code FTRelationshipPatchTest} template-method overrides on
 * a generated {@code {Entity}FT} for an entity that owns a
 * {@code @Relationship(patchable = true)} collection.
 *
 * <p>
 * The generated {@code seedPatchableOwnerWithLinks()} persists two
 * target rows, links them to a freshly persisted owner through the
 * relationship collection setter, and persists a third unlinked target;
 * it stashes the linked and unlinked ids on instance fields the other
 * hooks return. {@code countLinkedTargets(String)} reads the persisted
 * collection size back through a fresh {@code EntityManager}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RelationshipPatchAccessMethods {

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** The seeding hook's name. */
    private static final String SEED_METHOD = "seedPatchableOwnerWithLinks";

    /** The counting hook's name. */
    private static final String COUNT_METHOD = "countLinkedTargets";

    /** The counting hook's parameter. */
    private static final String OWNER_ID_PARAM = "ownerId";

    /** The local holding the seeded owner. */
    private static final String OWNER_LOCAL = "owner";

    /** The local holding the seeded unlinked target. */
    private static final String UNLINKED_LOCAL = "unlinked";

    /** Stashes the linked ids on the instance. */
    private static final String STASH_LINKED
        = "this.$N = $T.of(linkedA.getId().toString(), linkedB.getId().toString())";

    /** Stashes the unlinked id on the instance. */
    private static final String STASH_UNLINKED = "this.$N = unlinked.getId().toString()";

    /** Returns the seeded owner's id. */
    private static final String RETURN_OWNER_ID = "return owner.getId().toString()";

    /** Instance field holding the seeded linked-target ids. */
    private static final String LINKED_IDS_FIELD = "relationshipPatchLinkedIds";

    /** Instance field holding the seeded unlinked-target id. */
    private static final String UNLINKED_ID_FIELD = "relationshipPatchUnlinkedId";

    /** Codegen literal opening a JPA try-with-resources EntityManager block. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Codegen literal beginning a JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Codegen literal committing a JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    /** Codegen format building one target row into a named local. */
    private static final String BUILD_TARGET = "final var $L = $L";

    /** Codegen literal persisting the first linked child. */
    private static final String PERSIST_LINKED_A = "em.persist(linkedA)";

    /** Codegen literal persisting the second linked child. */
    private static final String PERSIST_LINKED_B = "em.persist(linkedB)";

    /** Codegen literal persisting the owner. */
    private static final String PERSIST_OWNER = "em.persist(owner)";

    /** Package holding the JDK collection / UUID types. */
    private static final String JAVA_UTIL = "java.util";

    /** The {@code java.util.List} type. */
    private static final ClassName LIST_TYPE = ClassName.get(JAVA_UTIL, "List");

    /** The {@code java.util.Set} type. */
    private static final ClassName SET_TYPE = ClassName.get(JAVA_UTIL, "Set");

    /** The {@code java.util.UUID} type. */
    private static final ClassName UUID_TYPE = ClassName.get(JAVA_UTIL, "UUID");

    private RelationshipPatchAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the relationship-patch suite should be mixed in:
     * the entity exposes {@code patchById} and owns a
     * {@code @Relationship(patchable = true)} collection.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final PropertyDescriptor collection = patchableCollection(metadata);
        return FtRelationSeeding.seedable(metadata)
            && flags.writes().hasPatchById()
            && collection != null
            && (metadata.adapterPlan().hasJpaOutput() || storedBesideTheRow(metadata, collection.relationship()));
    }

    /**
     * Adds the relationship-patch template-method overrides and the
     * supporting instance fields to the builder when the suite applies;
     * otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param store       the store the rows are written into
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final FtStoreSeeding.Store store) {

        if (!applies(metadata, flags)) {

            return;
        }
        final PropertyDescriptor relationship = Objects.requireNonNull(patchableCollection(metadata));
        final RelationshipDescriptor descriptor = relationship.relationship();
        final String relationshipField = relationship.fieldName();

        typeBuilder.addField(listOfString(), LINKED_IDS_FIELD, Modifier.PRIVATE);
        typeBuilder.addField(String.class, UNLINKED_ID_FIELD, Modifier.PRIVATE);
        typeBuilder.addMethod(seedMethod(metadata, descriptor, relationshipField, store));
        typeBuilder.addMethod(returnFieldMethod("currentlyLinkedTargetIds", listOfString(), LINKED_IDS_FIELD));
        typeBuilder.addMethod(returnFieldMethod("unlinkedTargetId", ClassName.get(String.class), UNLINKED_ID_FIELD));
        typeBuilder.addMethod(stringConstantMethod("patchRelationshipPointer", "/" + relationshipField));
        typeBuilder.addMethod(stringConstantMethod("mergePatchRelationshipField", relationshipField));
        typeBuilder.addMethod(countMethod(metadata, relationshipField, store));
    }

    // A many-to-many is a join-table row, an inverse one-to-many the child's own foreign key: both are written
    // beside the owner's row. A one-to-many Spring Data JDBC owns as part of its aggregate is written with it, and
    // is not patched from ids.
    private static boolean storedBesideTheRow(final EntityMetadata metadata, final RelationshipDescriptor descriptor) {

        return descriptor.type() == RelationshipDescriptor.Type.MANY_TO_MANY
            || descriptor.type() == RelationshipDescriptor.Type.ONE_TO_MANY
                && !descriptor.mappedBy().isEmpty()
                && !metadata.adapterPlan().hasJdbcOutput();
    }

    private static MethodSpec relationalSeedMethod(
        final EntityMetadata metadata, final RelationshipDescriptor descriptor, final FtStoreSeeding.Store store) {

        final ClassName target = descriptor.targetSourceType();
        final ClassName targetBuilder = ClassName.get(target.packageName(), target.simpleName() + BUILDER_SUFFIX);
        final ClassName ownerBuilder
            = ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + BUILDER_SUFFIX);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(SEED_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class);
        FtStoreSeeding.storeAs(method, store, OWNER_LOCAL,
            FtStoreSeeding.Row.of(metadata, CodeBlock.of("$T.a$L()", ownerBuilder, metadata.entitySimpleName())));

        for (int index = 0; index < 2; index++) {

            final String local = "linked" + (char) ('A' + index);
            final CodeBlock row = SeedRows.entity(targetBuilder, target.simpleName(), index);

            if (descriptor.type() == RelationshipDescriptor.Type.MANY_TO_MANY) {

                FtStoreSeeding.storeAs(method, store, local, FtStoreSeeding.Row.target(descriptor, row));
                FtRelationSeeding.link(method, store, FtRelationSeeding.Links.joinTable(metadata, descriptor),
                    OWNER_LOCAL, local);
            } else {

                FtStoreSeeding.storeAs(method, store, local,
                    FtRelationSeeding.childOf(store, descriptor, row, OWNER_LOCAL));
            }
        }
        FtStoreSeeding.storeAs(method, store, UNLINKED_LOCAL,
            FtStoreSeeding.Row.target(descriptor, SeedRows.entity(targetBuilder, target.simpleName(), 2)));
        return method.addStatement(STASH_LINKED, LINKED_IDS_FIELD, LIST_TYPE)
            .addStatement(STASH_UNLINKED, UNLINKED_ID_FIELD)
            .addStatement(RETURN_OWNER_ID)
            .build();
    }

    private static MethodSpec seedMethod(
        final EntityMetadata metadata, final RelationshipDescriptor descriptor, final String relationshipField,
        final FtStoreSeeding.Store store) {

        if (store.kind() != FtStoreSeeding.Kind.JPA) {

            return relationalSeedMethod(metadata, descriptor, store);
        }

        final ClassName target = descriptor.targetSourceType();
        final ClassName targetBuilder = ClassName.get(target.packageName(), target.simpleName() + BUILDER_SUFFIX);
        final ClassName ownerBuilder
            = ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + BUILDER_SUFFIX);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(SEED_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .beginControlFlow(EM_OPEN)
            .addStatement(EM_TX_BEGIN);

        if (isInverseOneToMany(descriptor)) {

            appendInverseSeed(method, ownerBuilder, targetBuilder, metadata.entitySimpleName(), target.simpleName(),
                descriptor.mappedBy());
        } else {

            appendOwningSeed(method, ownerBuilder, targetBuilder, metadata.entitySimpleName(), target.simpleName(),
                relationshipField);
        }
        return method.addStatement(BUILD_TARGET, UNLINKED_LOCAL, SeedRows.entity(targetBuilder, target.simpleName(), 2))
            .addStatement("em.persist(unlinked)")
            .addStatement(EM_TX_COMMIT)
            .addStatement(STASH_LINKED, LINKED_IDS_FIELD, LIST_TYPE)
            .addStatement(STASH_UNLINKED, UNLINKED_ID_FIELD)
            .addStatement(RETURN_OWNER_ID)
            .endControlFlow()
            .build();
    }

    private static void appendOwningSeed(
        final MethodSpec.Builder method, final ClassName ownerBuilder, final ClassName targetBuilder,
        final String ownerSimpleName, final String targetSimpleName, final String relationshipField) {

        method.addStatement(BUILD_TARGET, "linkedA", SeedRows.entity(targetBuilder, targetSimpleName, 0))
            .addStatement(BUILD_TARGET, "linkedB", SeedRows.entity(targetBuilder, targetSimpleName, 1))
            .addStatement(PERSIST_LINKED_A)
            .addStatement(PERSIST_LINKED_B)
            .addStatement("final var owner = $T.a$L().toBuilder().$N($T.of(linkedA, linkedB)).build()", ownerBuilder,
                ownerSimpleName, relationshipField, SET_TYPE)
            .addStatement(PERSIST_OWNER);
    }

    private static void appendInverseSeed(
        final MethodSpec.Builder method, final ClassName ownerBuilder, final ClassName targetBuilder,
        final String ownerSimpleName, final String targetSimpleName, final String mappedBy) {

        method.addStatement("final var owner = $T.a$L()", ownerBuilder, ownerSimpleName)
            .addStatement(PERSIST_OWNER)
            .addStatement("final var linkedA = $L.toBuilder().$N(owner).build()",
                SeedRows.entity(targetBuilder, targetSimpleName, 0), mappedBy)
            .addStatement("final var linkedB = $L.toBuilder().$N(owner).build()",
                SeedRows.entity(targetBuilder, targetSimpleName, 1), mappedBy)
            .addStatement(PERSIST_LINKED_A)
            .addStatement(PERSIST_LINKED_B);
    }

    private static boolean isInverseOneToMany(final RelationshipDescriptor descriptor) {

        return descriptor.type() == RelationshipDescriptor.Type.ONE_TO_MANY
            && descriptor.bidirectional()
            && !descriptor.mappedBy().isEmpty();
    }

    private static MethodSpec countMethod(
        final EntityMetadata metadata, final String relationshipField, final FtStoreSeeding.Store store) {

        if (store.kind() != FtStoreSeeding.Kind.JPA) {

            final RelationshipDescriptor descriptor
                = Objects.requireNonNull(patchableCollection(metadata)).relationship();
            final FtRelationSeeding.Links links;

            if (descriptor.type() == RelationshipDescriptor.Type.MANY_TO_MANY) {

                links = FtRelationSeeding.Links.joinTable(metadata, descriptor);
            } else {

                links = FtRelationSeeding.Links.childTable(metadata, descriptor);
            }
            return MethodSpec.methodBuilder(COUNT_METHOD)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(long.class)
                .addParameter(String.class, OWNER_ID_PARAM, Modifier.FINAL)
                .addStatement("return $L",
                    FtRelationSeeding.countOf(store, links, CodeBlock.of("$T.fromString(ownerId)", UUID_TYPE)))
                .build();
        }

        final ClassName ownerEntity = metadata.entityTypeName();
        final String collectionGetter = "get" + NamingConventions.capitalize(relationshipField);
        return MethodSpec.methodBuilder(COUNT_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .addParameter(String.class, OWNER_ID_PARAM, Modifier.FINAL)
            .beginControlFlow(EM_OPEN)
            .addStatement("final var owner = em.find($T.class, $T.fromString(ownerId))", ownerEntity, UUID_TYPE)
            .addStatement("return owner.$L().size()", collectionGetter)
            .endControlFlow()
            .build();
    }

    private static MethodSpec returnFieldMethod(final String name, final TypeName returns, final String field) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns)
            .addStatement("return this.$N", field)
            .build();
    }

    private static MethodSpec stringConstantMethod(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }

    private static TypeName listOfString() {

        return ParameterizedTypeName.get(LIST_TYPE, ClassName.get(String.class));
    }

    private static @Nullable PropertyDescriptor patchableCollection(final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null && relationship.isCollection() && relationship.codegen().patchable()) {

                return property;
            }
        }
        return null;
    }
}
