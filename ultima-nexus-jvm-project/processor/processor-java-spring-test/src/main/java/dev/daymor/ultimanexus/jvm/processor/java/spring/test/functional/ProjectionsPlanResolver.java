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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionColumn;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.projection.SourceProjectionConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves a {@link ProjectionsPlan} for the
 * {@code FTNamedProjectionsTest} mixin: the by-id and collection path
 * segments and the ordered component names of every projection record
 * listed in {@code @Queryable(projections = {...})}.
 *
 * <p>
 * The projection descriptors are not on {@link EntityMetadata}; they are
 * resolved here from the source {@link javax.lang.model.element.TypeElement} through
 * {@link SourceProjectionConfigReader}, where the processing
 * {@link javax.lang.model.util.Elements} utility is available. When the entity declares no
 * projection the plan is {@code null} and the suite is skipped.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ProjectionsPlanResolver {

    private ProjectionsPlanResolver() {

        // Not instantiable
    }

    /**
     * Resolves the projections plan, or {@code null} when the entity
     * declares no projection.
     *
     * @param  element     the entity source element
     * @param  metadata    the resolved entity metadata
     * @param  queryConfig the resolved query block
     * @param  environment the neutral processing environment
     * @return             the plan, or {@code null}
     */
    public static @Nullable ProjectionsPlan resolve(
        final SourceType element, final EntityMetadata metadata, final QueryConfig queryConfig,
        final SourceEnvironment environment) {

        final ProjectionConfig config = SourceProjectionConfigReader.read(element, metadata, queryConfig, environment);

        if (!config.enabled()) {

            return null;
        }
        final List<ProjectionsPlan.Projection> projections = new ArrayList<>(config.projections().size());

        for (final ProjectionDescriptor descriptor: config.projections()) {

            projections.add(new ProjectionsPlan.Projection(descriptor.byIdSegment(), descriptor.collectionSegment(),
                componentNames(descriptor)));
        }
        return new ProjectionsPlan(projections);
    }

    private static List<String> componentNames(final ProjectionDescriptor descriptor) {

        final List<String> names = new ArrayList<>(descriptor.columns().size());

        for (final ProjectionColumn column: descriptor.columns()) {

            names.add(column.componentName());
        }
        return names;
    }
}
