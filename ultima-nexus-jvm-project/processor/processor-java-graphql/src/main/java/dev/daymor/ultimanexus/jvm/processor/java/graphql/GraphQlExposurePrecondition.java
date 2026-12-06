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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses, at compile time, an {@code @ExposeGraphQl} entity the generated
 * GraphQL resolver could not serve correctly.
 *
 * <p>
 * The resolver enforces a {@code @Secured} entity's role matrix on every
 * query, mutation and subscription it publishes, and drives the same
 * use-case service the HTTP transport drives. Some declarations reach
 * further than that, and publishing the fields anyway would either open over
 * GraphQL what the same entity closes over HTTP, or emit a resolver that
 * does not compile:
 * </p>
 * <ul>
 * <li>{@code @PreAuth} expressions, which are written against an HTTP
 * handler's arguments and have no counterpart among a resolver's;</li>
 * <li>{@code @Secured(fieldAccess = true)}, whose per-field masking is
 * applied when a response is serialised to JSON by the HTTP transport,
 * never to the fields the GraphQL engine selects;</li>
 * <li>on the reactive stack, a collection mapped by a many-to-many field of
 * the related entity: R2DBC reaches those rows only through the join table,
 * which the batched read of the related entity cannot filter on;</li>
 * <li>{@code @OwnedBy}, whose owner narrowing needs a generated DTO on the
 * blocking stack, which the resolver does not build;</li>
 * <li>a generated DTO on the blocking stack, whose use-case service works
 * on the DTO's domain model while the resolver builds and returns the
 * generated persistence type;</li>
 * <li>a relationship field whose related entity is {@code @Secured} with
 * read roles that do not admit every caller this entity admits: the field
 * is resolved for whoever may read or write this entity, and would hand
 * out rows the related entity refuses them.</li>
 * </ul>
 *
 * {@snippet :
 *
 * boolean ok = GraphQlExposurePrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlAccessRoles
 * @since  0.9.0
 */
public final class GraphQlExposurePrecondition {

    /** Opens every diagnostic. */
    private static final String PREFIX = "@ExposeGraphQl on entity ";

    /** The annotation whose read roles a relationship field must respect. */
    private static final String SECURED = Secured.class.getName();

    /** Closes a diagnostic whose way out is to stop exposing the entity over GraphQL. */
    private static final String OR_REMOVE_EXPOSURE = ", or remove @ExposeGraphQl.";

    /** The {@code @Secured} attribute naming the roles that may read. */
    private static final String READ_ROLES = "readRoles";

    private GraphQlExposurePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that an {@code @ExposeGraphQl} entity declares nothing the
     * GraphQL resolver cannot honour.
     *
     * <p>
     * Inert for an entity that publishes no GraphQL schema. Otherwise each
     * unsupported declaration is reported as an error anchored on
     * {@code type}, so one compilation lists them all.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  type        the source declaration diagnostics are anchored on.
     * @param  environment the environment diagnostics are reported through,
     *                     and related declarations are resolved from.
     * @return             {@code true} when the entity publishes no GraphQL
     *                     schema or everything it declares holds over
     *                     GraphQL.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        if (!metadata.adapterPlan().hasGraphQlInput()) {

            return true;
        }
        final boolean guardHonoured = roleGuardHonoured(metadata, type, environment);
        final boolean ownershipHonoured = ownershipHonoured(metadata, type, environment);
        final boolean linksGuarded = relationshipsGuarded(metadata, type, environment);
        final boolean linksBatchable = reactiveLinksBatchable(metadata, type, environment);
        return modelSupported(metadata, type,
            environment) && guardHonoured && ownershipHonoured && linksGuarded && linksBatchable;
    }

    private static boolean roleGuardHonoured(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();

        if (!security.enabled()) {

            return true;
        }
        final String entity = metadata.entitySimpleName();
        boolean honoured = true;

        if (security.preAuth().hasAnyExpression()) {

            honoured = reject(environment, preAuthMessage(entity), type);
        }

        if (security.fieldAccess()) {

            honoured = reject(environment, fieldAccessMessage(entity), type);
        }
        return honoured;
    }

    private static boolean reactiveLinksBatchable(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        if (!metadata.adapterPlan().isReactive()) {

            return true;
        }
        boolean batchable = true;

        for (final PropertyDescriptor property: new GraphQlSurface(metadata).batchedRelationships()) {

            if (Objects.requireNonNull(property.relationship()).type() == RelationshipDescriptor.Type.MANY_TO_MANY) {

                batchable = reject(environment,
                    reactiveManyToManyMessage(metadata.entitySimpleName(), property.fieldName()), type);
            }
        }
        return batchable;
    }

    private static boolean ownershipHonoured(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        return !metadata.owned() || reject(environment, ownershipMessage(metadata.entitySimpleName()), type);
    }

    // The ownership rule above already reports an owned entity, whose DTO is a consequence of @OwnedBy.
    private static boolean modelSupported(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        return metadata.owned()
            || metadata.adapterPlan().carriesGeneratedEntityEndToEnd()
            || metadata.naming().dtoTypology().isSame()
            || reject(environment, dtoMessage(metadata.entitySimpleName()), type);
    }

    private static boolean relationshipsGuarded(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();
        boolean guarded = true;

        for (final PropertyDescriptor property: new GraphQlSurface(metadata).batchedRelationships()) {

            final ClassName target = Objects.requireNonNull(property.relationship()).targetSourceType();
            final boolean handsOutRefusedRows = environment.findType(target.canonicalName())
                .flatMap(related -> related.annotation(SECURED))
                .map(secured -> !admitsEveryCaller(secured.stringArrayValue(READ_ROLES), security))
                .orElse(false);

            if (handsOutRefusedRows) {

                guarded = reject(environment,
                    linkMessage(metadata.entitySimpleName(), property.fieldName(), target.simpleName()), type);
            }
        }
        return guarded;
    }

    /**
     * Returns whether the related entity's read roles admit every caller
     * this entity's resolver answers with a row.
     *
     * <p>
     * The relationship field is resolved for whoever may read this entity,
     * and for whoever may write it, since a mutation returns the row it
     * wrote and may select the field too. An empty list on either side means
     * any authenticated caller, which a non-empty list on the related side
     * does not cover. An entity that is not secured itself answers callers
     * the related entity has never vetted.
     * </p>
     *
     * @param  relatedReadRoles the related entity's read roles.
     * @param  security         this entity's security configuration.
     * @return                  {@code true} when no caller reaches a
     *                          related row its own entity would refuse.
     */
    private static boolean admitsEveryCaller(final List<String> relatedReadRoles, final SecurityConfig security) {

        if (relatedReadRoles.isEmpty()) {

            return security.enabled();
        }

        if (!security.enabled()) {

            return false;
        }
        final SecurityRoleMatrix matrix = security.roleMatrix();
        return covers(relatedReadRoles, matrix.readRoles()) && covers(relatedReadRoles, matrix.writeRoles());
    }

    private static boolean covers(final List<String> relatedReadRoles, final List<String> admitted) {

        return !admitted.isEmpty() && relatedReadRoles.containsAll(admitted);
    }

    private static boolean reject(final SourceEnvironment environment, final String message, final SourceType type) {

        environment.error(message, type);
        return false;
    }

    private static String reactiveManyToManyMessage(final String entity, final String field) {

        return PREFIX
            + entity
            + " cannot resolve '"
            + field
            + "' on the reactive stack: the collection is mapped by a many-to-many field, whose rows R2DBC reaches "
            + "only through the join table, and the GraphQL resolver loads a page's related rows with one filtered "
            + "read of the related entity. Read the collection through its REST link endpoints, map it by a to-one "
            + "field of the related entity"
            + OR_REMOVE_EXPOSURE;
    }

    private static String preAuthMessage(final String entity) {

        return PREFIX
            + entity
            + " cannot enforce its @PreAuth expressions: they are written against an HTTP handler's arguments, "
            + "which a GraphQL resolver does not share. Express the rule through "
            + "@Secured(readRoles/writeRoles/deleteRoles), which GraphQL enforces per operation"
            + OR_REMOVE_EXPOSURE;
    }

    private static String fieldAccessMessage(final String entity) {

        return PREFIX
            + entity
            + " cannot apply @Secured(fieldAccess = true): restricted fields are masked when the HTTP transport "
            + "serialises a response to JSON, and the GraphQL engine would return them unmasked to any caller that "
            + "selects them. Keep restricted fields on an entity that is not exposed over GraphQL"
            + OR_REMOVE_EXPOSURE;
    }

    private static String ownershipMessage(final String entity) {

        return PREFIX
            + entity
            + " cannot narrow rows to their @OwnedBy owner: an owned entity needs a generated DTO, which the "
            + "generated GraphQL resolver does not support. Expose the owned entity over REST, which narrows every "
            + "read and write to the caller.";
    }

    private static String dtoMessage(final String entity) {

        return PREFIX
            + entity
            + " cannot be generated alongside @GenerateDto on the blocking stack: the use-case service then works "
            + "on the DTO's domain model, while the GraphQL resolver builds and returns the generated persistence "
            + "type. Use @GenerateDto(mode = GenerateDtoMode.NONE) for an entity exposed over GraphQL.";
    }

    private static String linkMessage(final String entity, final String field, final String related) {

        return PREFIX
            + entity
            + " cannot publish its '"
            + field
            + "' field: "
            + related
            + " is @Secured, and the field is resolved for every caller "
            + entity
            + "'s queries and mutations admit, so a caller "
            + related
            + "'s read roles refuse could read "
            + related
            + " rows through it. Secure "
            + entity
            + " with read and write roles that "
            + related
            + "'s readRoles also list, or leave the relationship off the GraphQL surface by exposing "
            + entity
            + " over REST.";
    }
}
