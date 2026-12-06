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
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RoundDeclarations;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTMessagingLinkTest} template-method override on a generated
 * {@code {Entity}MessagingFT} for a message-driven entity carrying link-only
 * many-to-many associations.
 *
 * <p>
 * The link suite seeds the owner and the target over their save commands, links
 * them, then unlinks them, so each association needs the target's own consumer
 * prefix, entity type, table and save payload alongside the join table and its
 * two foreign-key columns. One invocation is emitted per qualifying association —
 * the consumer generator emits a link / unlink pair for every one of them, so
 * covering only the first would leave the rest silently untested. The target's
 * metadata is resolved from the round's types, so its save payload is synthesised
 * by the same neutral body builder the owner's is — the join table and columns
 * are named by the same rule the entity mapping and the migration use.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MessagingLinkAccessMethods {

    /** The suffix the generated link consumer bean carries. */
    private static final String LINK_SUFFIX = "Link";

    /** The suffix the generated unlink consumer bean carries. */
    private static final String UNLINK_SUFFIX = "Unlink";

    /** The entity-class suffix the messaging discriminator carries. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The save consumer operation suffix the target row is seeded through. */
    private static final String SAVE_SUFFIX = "Save";

    private MessagingLinkAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the link message suite applies — the entity is
     * message-driven, persists to a relational store, and carries a link-only
     * many-to-many relationship whose target resolves in this round.
     *
     * @param  metadata the entity metadata
     * @param  round    the round's declarations, the target is resolved from
     * @return          {@code true} when the link message suite applies
     */
    static boolean applies(final EntityMetadata metadata, final RoundDeclarations round) {

        return !linkPlans(metadata, round).isEmpty();
    }

    /**
     * Returns the consumer bean names the link suite drives — the link and unlink
     * consumers plus the target's own save consumer, which seeds the row the link
     * points at — so they are named in
     * {@code spring.cloud.function.definition}.
     *
     * @param  metadata the entity metadata
     * @param  prefix   the entity's consumer bean-name prefix
     * @param  round    the round's declarations, the target is resolved from
     * @return          the link consumer bean names, empty when none applies
     */
    static
        List<String> consumerNames(final EntityMetadata metadata, final String prefix, final RoundDeclarations round) {

        final List<String> names = new ArrayList<>();

        for (final LinkPlan plan: linkPlans(metadata, round)) {

            names.add(prefix + plan.linkSuffix());
            names.add(prefix + plan.unlinkSuffix());
            names.add(plan.target().prefix() + SAVE_SUFFIX);
        }
        return names;
    }

    /**
     * Adds the link-invocation override when the suite applies.
     *
     * @param typeBuilder the messaging FT class builder
     * @param metadata    the entity metadata
     * @param round       the round's declarations, the target is resolved from
     */
    static
        void addAll(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final RoundDeclarations round) {

        final List<LinkPlan> plans = linkPlans(metadata, round);

        if (plans.isEmpty()) {

            return;
        }
        typeBuilder.addMethod(invocationsMethod(plans));
    }

    private static MethodSpec invocationsMethod(final List<LinkPlan> plans) {

        final ParameterizedTypeName listType
            = ParameterizedTypeName.get(ClassName.get(List.class), SpringTestClassNames.FT_MESSAGING_LINK_INVOCATION);
        final CodeBlock invocations
            = CodeBlock.join(plans.stream().map(MessagingLinkAccessMethods::invocation).toList(), ", ");

        return MethodSpec.methodBuilder("messagingLinkInvocations")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(listType)
            .addStatement("return $T.of($L)", List.class, invocations)
            .build();
    }

    private static CodeBlock invocation(final LinkPlan plan) {

        final CodeBlock target = CodeBlock.of("new $T($S, $S, $S, $S)", SpringTestClassNames.FT_MESSAGING_LINK_TARGET,
            plan.target().prefix(), plan.target().entityType(), plan.target().table(), plan.target().savePayload());

        return CodeBlock.of("new $T($S, $S, $L, $S, $S, $S)", SpringTestClassNames.FT_MESSAGING_LINK_INVOCATION,
            plan.linkSuffix(), plan.unlinkSuffix(), target, plan.joinTable(), plan.ownerColumn(), plan.targetColumn());
    }

    private static List<LinkPlan> linkPlans(final EntityMetadata metadata, final RoundDeclarations round) {

        if (!metadata.adapterPlan().hasMessagingInput() || !metadata.adapterPlan().hasRelationalStore()) {

            return List.of();
        }
        final List<LinkPlan> plans = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            final LinkPlan plan = planFor(metadata, property, round);

            if (plan != null) {

                plans.add(plan);
            }
        }
        return plans;
    }

    private static @Nullable LinkPlan planFor(
        final EntityMetadata metadata, final PropertyDescriptor property, final RoundDeclarations round) {

        final RelationshipDescriptor relationship = linkRelationship(property);

        if (relationship == null) {

            return null;
        }
        return round.metadataOf(relationship.targetSourceType())
            .map(target -> buildPlan(metadata, property, relationship, target))
            .orElse(null);
    }

    private static @Nullable RelationshipDescriptor linkRelationship(final PropertyDescriptor property) {

        if (!property.isRelationship()) {

            return null;
        }
        final RelationshipDescriptor relationship = property.relationship();

        if (relationship == null
            || relationship.type() != RelationshipDescriptor.Type.MANY_TO_MANY
            || !relationship.link()
            || relationship.joinTable()) {

            return null;
        }
        return relationship;
    }

    private static LinkPlan buildPlan(
        final EntityMetadata metadata, final PropertyDescriptor property, final RelationshipDescriptor relationship,
        final EntityMetadata target) {

        final String ownerSimple = metadata.entitySimpleName();
        final String targetSimple = relationship.targetSourceType().simpleName();
        final String field = NamingConventions.capitalize(property.fieldName());

        final TargetPlan targetPlan
            = new TargetPlan(NamingConventions.decapitalize(targetSimple), targetSimple + ENTITY_SUFFIX,
                NamingConventions.toSnakeCase(targetSimple), FtRequestBodyEmitter.unprivilegedBodyObject(target));

        return new LinkPlan(field + LINK_SUFFIX, field + UNLINK_SUFFIX, targetPlan,
            NamingConventions.joinTableName(ownerSimple, targetSimple), NamingConventions.joinColumnName(ownerSimple),
            NamingConventions.joinColumnName(targetSimple));
    }

    /**
     * The resolved link surface for one many-to-many association.
     *
     * @param linkSuffix   the link consumer operation suffix
     * @param unlinkSuffix the unlink consumer operation suffix
     * @param target       the association target's own messaging surface
     * @param joinTable    the association's join table
     * @param ownerColumn  the owner foreign-key column
     * @param targetColumn the target foreign-key column
     */
    private record LinkPlan(
        String linkSuffix, String unlinkSuffix, TargetPlan target, String joinTable, String ownerColumn,
        String targetColumn) {

    }

    /**
     * The association target's own messaging surface, used to seed the row the
     * link points at.
     *
     * @param prefix      the target's consumer bean-name prefix
     * @param entityType  the target's entity-type discriminator
     * @param table       the target's table name
     * @param savePayload a valid save payload for the target
     */
    private record TargetPlan(String prefix, String entityType, String table, String savePayload) {

    }
}
