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

package dev.daymor.ultimanexus.jvm.processor.common.projection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the projection configuration of an entity from a language-neutral type.
 *
 * <p>
 * A projection is named by class, not handed in as a declaration, so this is the
 * first reader that resolves a type through
 * {@link SourceEnvironment#findType(String)}. A name that does not resolve is
 * skipped rather than failing the round — the projection may legitimately be
 * declared in a module that is not on this compilation's path.
 * </p>
 *
 * <p>
 * The columns come from the projection's properties, which for the record a
 * projection is are exactly its components, in declaration order. A projection
 * declared as something other than a record contributes its readable state
 * instead of nothing, which is the more useful reading of the same intent.
 * </p>
 *
 * {@snippet :
 *
 * ProjectionConfig config = SourceProjectionConfigReader.read(entityType, metadata, queryConfig, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    ProjectionConfig
 * @since  0.9.0
 */
public final class SourceProjectionConfigReader {

    /** The FQN of the {@code @Queryable} annotation. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The attribute listing the projection types. */
    private static final String PROJECTIONS_ATTR = "projections";

    private SourceProjectionConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the projection configuration, without multi-hop registrations.
     *
     * @param  entityType  the annotated entity type
     * @param  metadata    the resolved entity metadata
     * @param  environment the environment used to resolve each projection type
     * @return             the resolved configuration, or
     *                     {@link ProjectionConfig#disabled()}
     */
    public static ProjectionConfig read(
        final SourceType entityType, final EntityMetadata metadata, final SourceEnvironment environment) {

        return read(entityType, metadata, QueryConfig.disabled(), environment);
    }

    /**
     * Reads the projection configuration, honouring the traversable multi-hop
     * scalar paths the query config exposes as projection leaves.
     *
     * @param  entityType  the annotated entity type
     * @param  metadata    the resolved entity metadata
     * @param  queryConfig the resolved query config
     * @param  environment the environment used to resolve each projection type
     * @return             the resolved configuration, or
     *                     {@link ProjectionConfig#disabled()} when no
     *                     projections are listed
     */
    public static ProjectionConfig read(
        final SourceType entityType, final EntityMetadata metadata, final QueryConfig queryConfig,
        final SourceEnvironment environment) {

        final List<String> projectionFqns = entityType.annotation(QUERYABLE_FQN)
            .map(queryable -> queryable.classArrayValue(PROJECTIONS_ATTR))
            .orElseGet(List::of);

        if (projectionFqns.isEmpty()) {

            return ProjectionConfig.disabled();
        }
        final ProjectionLeafCatalogue catalogue = ProjectionLeafCatalogue.of(metadata, queryConfig);
        final List<ProjectionDescriptor> descriptors = new ArrayList<>(projectionFqns.size());

        for (final String fqn: projectionFqns) {

            final ProjectionDescriptor descriptor = describe(fqn, metadata.entitySimpleName(), catalogue, environment);

            if (descriptor != null) {

                descriptors.add(descriptor);
            }
        }
        return new ProjectionConfig(metadata.packageName(), metadata.entitySimpleName(), descriptors);
    }

    private static @Nullable ProjectionDescriptor describe(
        final String fqn, final String entitySimpleName, final ProjectionLeafCatalogue catalogue,
        final SourceEnvironment environment) {

        final Optional<SourceType> projection = environment.findType(fqn);

        if (projection.isEmpty()) {

            return null;
        }
        final List<ProjectionColumn> columns = new ArrayList<>();
        final Set<String> joinPaths = new LinkedHashSet<>();

        for (final SourceProperty component: projection.get().properties()) {

            resolveColumn(component.simpleName(), catalogue, columns, joinPaths);
        }
        final ClassName projectionType = projection.get().className();

        return new ProjectionDescriptor(projectionType,
            ProjectionEndpointNaming.collectionSegment(projectionType.simpleName(), entitySimpleName),
            ProjectionEndpointNaming.byIdSegment(projectionType.simpleName(), entitySimpleName), columns, joinPaths);
    }

    private static void resolveColumn(
        final String componentName, final ProjectionLeafCatalogue catalogue, final List<ProjectionColumn> columns,
        final Set<String> joinPaths) {

        final ProjectionLeafCatalogue.ResolvedLeaf leaf = catalogue.resolve(componentName);

        if (leaf == null) {

            return;
        }
        columns.add(new ProjectionColumn(componentName, leaf.selectExpression()));
        joinPaths.addAll(leaf.joinPaths());
    }
}
