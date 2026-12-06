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

import java.util.List;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ProjectionStackGenerator;

/**
 * Emits the per-projection hexagonal stack (repository, repository
 * impl, service, input adapter, controller) for every record
 * listed in {@code @Queryable(projections = {...})} on the source
 * entity.
 *
 * <p>
 * An entity persisted through R2DBC gets the reactive stack
 * ({@link ReactiveProjectionStackGenerator}); every other supported entity gets the blocking one.
 * Each projection's controller maps {@code GET /<entity>/<collection-segment>}
 * and {@code GET /<entity>/{id}/<by-id-segment>}; the entity's
 * primary {@code @RestController} is left untouched so a class is
 * never asked to implement the same parameterised MVC interface
 * twice. When the resolved configuration is
 * {@link ProjectionConfig#disabled()} this coordinator appends
 * nothing. The {@code filterEnabled} flag is forwarded to the
 * generator so the per-projection repository, input adapter and
 * controller wire the filter chain when the entity carries
 * {@code @Queryable(filterable = true)}.
 * </p>
 *
 * {@snippet :
 *
 * final List<JavaFile> files = new ArrayList<>();
 *
 * new ProjectionCoordinator(metadata, processorName, projectionConfig, queryConfig.filterEnabled()).appendTo(files);
 * }
 *
 * @param  metadata         the entity metadata shared by every generator
 * @param  processorName    the canonical processor name forwarded to each generator
 * @param  projectionConfig the resolved projection configuration
 * @param  filterEnabled    whether the source entity declares
 *                          {@code @Queryable(filterable = true)}
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
record ProjectionCoordinator(
    EntityMetadata metadata, String processorName, ProjectionConfig projectionConfig, boolean filterEnabled) {

    /**
     * Appends the per-projection stack files to {@code sink};
     * appends nothing when no projections are declared.
     *
     * @param sink the destination list of Java files
     */
    void appendTo(final List<JavaFile> sink) {

        if (!projectionConfig.enabled()) {

            return;
        }

        for (final ProjectionDescriptor descriptor: projectionConfig.projections()) {

            if (metadata.adapterPlan().hasR2dbcOutput()) {

                sink.addAll(new ReactiveProjectionStackGenerator(metadata, descriptor, processorName, filterEnabled)
                    .generate());
            } else {

                sink.addAll(
                    new ProjectionStackGenerator(metadata, descriptor, processorName, filterEnabled).generate());
            }
        }
    }
}
