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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionEndpointNaming;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionLeafCatalogue;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Validates the projection types listed in
 * {@code @Queryable(projections = {...})} on a source entity
 * before any projection codegen runs.
 *
 * <p>
 * Each listed type must satisfy the projection contract:
 * </p>
 * <ul>
 * <li>It is a Java {@code record} — interface projections are
 * rejected because they force a reflection-backed proxy per
 * result row, whereas a record is instantiated directly by a
 * JPQL constructor expression.</li>
 * <li>It {@code implements Projection<{Entity}Entity>}, naming the
 * generated entity type it views.</li>
 * <li>It declares at least one canonical-constructor component,
 * and every component name resolves against the entity's leaf
 * catalogue — a scalar leaf ({@code name}), an embeddable leaf in
 * camel-concatenated form ({@code addressCity} for
 * {@code address.city}), or the {@code id} of a singular
 * ({@code *ToOne}) relationship ({@code companyId}). A component
 * whose name begins with a singular relationship name is accepted
 * here as a relationship-leaf reference and verified against the
 * target entity when projection codegen lands. A component naming
 * a collection ({@code *ToMany}) relationship is rejected — a
 * constructor expression cannot produce a collection.</li>
 * </ul>
 *
 * <p>
 * Named projections run on the JPA output adapter with the blocking MVC controller (the runtime reads through
 * the {@code EntityManager}) and on the R2DBC output adapter with the reactive WebFlux controller (the runtime
 * reads through {@code R2dbcProjectionReader}). An entity persisted through Spring Data JDBC or jOOQ, or
 * exposed reactively without R2DBC, is refused with an error naming the store instead of being skipped or
 * handed generated code that cannot compile. On R2DBC a component must be a column of the entity's own row: a
 * scalar property, or the id of a to-one relationship ({@code companyId}); a value reached through an embeddable
 * or across a relationship is refused, since the reactive store reads one table row per projection.
 * </p>
 *
 * <p>
 * Two projections on the same entity that derive the same endpoint
 * segment are rejected, since the framework maps one path segment
 * per projection.
 * </p>
 *
 * {@snippet :
 *
 * if (!ProjectionPrecondition.check(metadata, queryConfig, type, environment)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ProjectionLeafCatalogue
 * @see    ProjectionEndpointNaming
 * @since  0.9.0
 */
// Every diagnostic in this validator goes through the environment; PMD reads each error(..) call as an
// unguarded logger call, so the exemption is declared once for the class rather than on each helper.
@SuppressWarnings("PMD.GuardLogStatement")
public final class ProjectionPrecondition {

    /** The {@code @Queryable} annotation FQN. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The {@code @Queryable#projections} attribute name. */
    private static final String PROJECTIONS_ATTR = "projections";

    /** The {@code Projection} marker interface FQN. */
    private static final String PROJECTION_FQN
        = "dev.daymor.ultimanexus.jvm.application.contract.projection.Projection";

    /** Common message prefix shared by every diagnostic kind. */
    private static final String MESSAGE_PREFIX = "Projection type '";

    /** Infix joining the projection FQN and a component name in component-level diagnostics. */
    private static final String COMPONENT_INFIX = "' component '";

    /** The segments of the select path of a scalar column: {@code c.name}. */
    private static final int SCALAR_PATH_SEGMENTS = 2;

    /** The segments of the select path of a to-one relationship's key: {@code c.company.id}. */
    private static final int KEY_PATH_SEGMENTS = 3;

    /** The last segment of a key path. */
    private static final String ID_SEGMENT = "id";

    private ProjectionPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies every projection type listed on the entity's
     * {@code @Queryable(projections = {...})}.
     *
     * @param  metadata    the entity metadata being processed
     * @param  queryConfig the resolved query config, used to
     *                     expose multi-hop
     *                     {@code @Filter(traversable = true)}
     *                     paths as projection leaves so the
     *                     filter and projection surfaces stay
     *                     in sync
     * @param  type        the annotated entity declaration.
     *                     used as the diagnostic location
     * @param  environment the environment diagnostics are reported through
     *                     and projection types are resolved with.
     * @return             {@code true} when no projection
     *                     violates the contract; {@code false}
     *                     when at least one error has been
     *                     reported and projection codegen
     *                     should be skipped for this entity
     */
    public static boolean check(
        final EntityMetadata metadata, final QueryConfig queryConfig, final SourceType type,
        final SourceEnvironment environment) {

        final List<String> projectionFqns = type.annotation(QUERYABLE_FQN)
            .map(annotation -> annotation.classArrayValue(PROJECTIONS_ATTR))
            .orElseGet(List::of);

        if (projectionFqns.isEmpty()) {

            return true;
        }

        if (!checkBackend(metadata, type, environment)) {

            return false;
        }
        final Target target = new Target(metadata, ProjectionLeafCatalogue.of(metadata, queryConfig),
            metadata.adapterPlan().hasR2dbcOutput());
        final Set<String> seenSegments = new LinkedHashSet<>(projectionFqns.size());
        boolean ok = true;

        for (final String fqn: projectionFqns) {

            if (!checkOne(fqn, target, seenSegments, environment, type)) {

                ok = false;
            }
        }
        return ok;
    }

    // The projection stack reads through the JPA EntityManager and the servlet controller; no other store has a
    // runtime for it, so an entity on one is refused here rather than handed JPA code that cannot compile.
    private static boolean checkBackend(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final String store = unsupportedStore(metadata);

        if (store == null) {

            return true;
        }
        environment.error("@Queryable(projections = ...) on entity "
            + metadata.entitySimpleName()
            + " is not supported on "
            + store
            + ": named projections are served on the JPA store (@PersistJpa, blocking MVC controller) and on the"
            + " reactive relational store (@PersistR2dbc, WebFlux controller)."
            + " Persist the entity with @PersistJpa, or remove the projections attribute and use ?fields= on the"
            + " regular endpoint.", origin);
        return false;
    }

    private static @Nullable String unsupportedStore(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        final String store;

        if (plan.hasR2dbcOutput()) {

            store = null;
        } else if (plan.hasJooqOutput()) {

            store = "the jOOQ store (@PersistJooq)";
        } else if (plan.hasJdbcOutput()) {

            store = "the Spring Data JDBC store (@PersistJdbc)";
        } else if (plan.isReactive()) {

            store = "a reactive stack";
        } else if (plan.hasJpaOutput()) {

            store = null;
        } else {

            store = "an entity without the JPA output adapter";
        }
        return store;
    }

    private static boolean checkOne(
        final String fqn, final Target target, final Set<String> seenSegments, final SourceEnvironment environment,
        final SourceElement origin) {

        final SourceType projection = environment.findType(fqn).orElse(null);

        if (projection == null) {

            environment.error(MESSAGE_PREFIX + fqn + "' cannot be resolved on the compile classpath.", origin);
            return false;
        }
        final boolean typeOk = checkProjectionType(projection, target, environment, origin);
        final boolean segmentOk = registerSegment(projection, target.metadata(), seenSegments, environment, origin);
        return typeOk && segmentOk;
    }

    private static boolean checkProjectionType(
        final SourceType projection, final Target target, final SourceEnvironment environment,
        final SourceElement origin) {

        final EntityMetadata metadata = target.metadata();

        boolean ok = true;

        if (projection.shape() != SourceShape.RECORD) {

            environment.error(MESSAGE_PREFIX + projection.qualifiedName() + "' must be a Java record.", origin);
            ok = false;
        }

        if (!implementsProjectionOfEntity(projection, metadata)) {

            environment.error(MESSAGE_PREFIX
                + projection.qualifiedName()
                + "' must implement Projection<"
                + metadata.entityTypeName().canonicalName()
                + ">.", origin);
            ok = false;
        }
        return checkComponents(projection, target, environment, origin) && ok;
    }

    private static boolean checkComponents(
        final SourceType projection, final Target target, final SourceEnvironment environment,
        final SourceElement origin) {

        final List<SourceProperty> components = projection.properties();

        if (components.isEmpty()) {

            environment.error(
                MESSAGE_PREFIX + projection.qualifiedName() + "' must declare at least one component to project.",
                origin);
            return false;
        }
        boolean ok = true;

        for (final SourceProperty component: components) {

            if (!checkComponent(component, projection, target, environment, origin)) {

                ok = false;
            }
        }
        return ok;
    }

    private static boolean checkComponent(
        final SourceProperty component, final SourceType projection, final Target target,
        final SourceEnvironment environment, final SourceElement origin) {

        final String name = component.simpleName();
        final ProjectionLeafCatalogue catalogue = target.catalogue();
        final ProjectionLeafCatalogue.ResolvedLeaf leaf = catalogue.resolve(name);

        if (leaf != null) {

            return !target.ownRowOnly() || checkOwnRow(leaf, projection, name, target, environment, origin);
        }

        if (catalogue.toManyRelationshipPrefixOf(name) != null) {

            environment.error(MESSAGE_PREFIX
                + projection.qualifiedName()
                + COMPONENT_INFIX
                + name
                + "' traverses a collection relationship, which a projection cannot do — a constructor expression"
                + " cannot produce a collection. Use ?expand= on the regular endpoint, or issue a separate request"
                + " for the collection.", origin);
        } else {

            environment.error(MESSAGE_PREFIX
                + projection.qualifiedName()
                + COMPONENT_INFIX
                + name
                + "' does not match any projectable field of the entity. Available: "
                + catalogue.availableNames()
                + '.', origin);
        }
        return false;
    }

    // A reactive relational projection reads one table row: only a column of the entity's own table can be
    // selected, which a leaf reached through an embeddable or across a relationship is not.
    private static boolean checkOwnRow(
        final ProjectionLeafCatalogue.ResolvedLeaf leaf, final SourceType projection, final String name,
        final Target target, final SourceEnvironment environment, final SourceElement origin) {

        if (isReadRestricted(target.metadata(), name)) {

            environment.error(MESSAGE_PREFIX
                + projection.qualifiedName()
                + COMPONENT_INFIX
                + name
                + "' is a @RestrictedField(onRead = true) property, and a reactive projection response carries no read"
                + " mask: leave it out of the projection and read it through the regular endpoint.", origin);
            return false;
        }

        if (leaf.joinPaths().isEmpty() && isOwnColumn(leaf.selectExpression().split("\\."), name, target)) {

            return true;
        }
        environment.error(MESSAGE_PREFIX
            + projection.qualifiedName()
            + COMPONENT_INFIX
            + name
            + "' is not a column of the entity's own row, which the reactive relational store requires: name a scalar"
            + " property, or the id of a to-one relationship (for example companyId). A value reached through an"
            + " embeddable or across a relationship is not supported on @PersistR2dbc.", origin);
        return false;
    }

    // The own row holds a scalar column (c.name) and the foreign key of a to-one relationship (c.company.id, stored
    // beside the row as companyId); a path through an embeddable has the same three segments but another middle.
    private static boolean isOwnColumn(final String[] path, final String name, final Target target) {

        return path.length == SCALAR_PATH_SEGMENTS
            || path.length == KEY_PATH_SEGMENTS
                && ID_SEGMENT.equals(path[KEY_PATH_SEGMENTS - 1])
                && path[1].equals(target.catalogue().toOneRelationshipPrefixOf(name));
    }

    private static boolean isReadRestricted(final EntityMetadata metadata, final String name) {

        final RestrictedFieldConfig restriction = metadata.dtoContext().securityConfig().restrictedFields().get(name);
        return restriction != null && restriction.onRead();
    }

    private static boolean implementsProjectionOfEntity(final SourceType projection, final EntityMetadata metadata) {

        final SourceTypeRef projectionInterface = findProjectionInterface(projection);

        if (projectionInterface == null) {

            return false;
        }
        final List<SourceTypeRef> typeArgs = projectionInterface.typeArguments();
        return typeArgs.size() == 1 && namesEntity(typeArgs.get(0), metadata);
    }

    private static @Nullable SourceTypeRef findProjectionInterface(final SourceType projection) {

        for (final SourceTypeRef iface: projection.interfaces()) {

            if (PROJECTION_FQN.equals(iface.qualifiedName())) {

                return iface;
            }
        }
        return null;
    }

    // The entity type may not exist yet: on the round that generates it, the projection's type argument
    // is still unresolved and the neutral model reports the name it was written as. Matching the
    // generated simple name keeps a forward reference valid instead of failing the first round.
    private static boolean namesEntity(final SourceTypeRef typeArg, final EntityMetadata metadata) {

        final String qualified = typeArg.qualifiedName();

        if (metadata.entityTypeName().canonicalName().equals(qualified)) {

            return true;
        }
        final int lastDot = qualified.lastIndexOf('.');
        final String simple;

        if (lastDot < 0) {

            simple = qualified;
        } else {

            simple = qualified.substring(lastDot + 1);
        }
        return (metadata.entitySimpleName() + "Entity").equals(simple);
    }

    private static boolean registerSegment(
        final SourceType projection, final EntityMetadata metadata, final Set<String> seenSegments,
        final SourceEnvironment environment, final SourceElement origin) {

        final String segment
            = ProjectionEndpointNaming.collectionSegment(projection.simpleName(), metadata.entitySimpleName());

        if (!seenSegments.add(segment)) {

            environment.error(MESSAGE_PREFIX
                + projection.qualifiedName()
                + "' derives the endpoint segment '"
                + segment
                + "', which another projection on the same entity already uses. Rename one of the projection"
                + " records.", origin);
            return false;
        }
        return true;
    }

    /**
     * What a projection is checked against.
     *
     * @param metadata   the entity the projection views.
     * @param catalogue  the entity's projectable leaves.
     * @param ownRowOnly whether the store reads one table row, so only the entity's own columns are projectable.
     */
    private record Target(EntityMetadata metadata, ProjectionLeafCatalogue catalogue, boolean ownRowOnly) {}
}
