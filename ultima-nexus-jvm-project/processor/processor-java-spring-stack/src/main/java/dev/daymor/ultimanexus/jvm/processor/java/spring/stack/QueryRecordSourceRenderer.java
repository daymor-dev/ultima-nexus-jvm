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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.querying.AggregateRequestRecordGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestRecordGenerator;

/**
 * Renders the typed query request records as source text.
 *
 * <p>
 * These records are emitted as source text rather than as a JavaPoet
 * {@code JavaFile}, so they cannot travel the file-based write path. Rendering
 * them separately from writing lets a caller that is not a javac processor —
 * a Kotlin symbol processor, for instance — write the same content through
 * whatever sink its own compiler provides.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, String> records = QueryRecordSourceRenderer.render(queryConfig, metadata, "proc.Name");
 *
 * for (Map.Entry<String, String> entry: records.entrySet()) {
 *
 *     environment.output().writeSource(entry.getKey(), entry.getValue(), origin);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    StackGenerationOrchestrator
 * @since  0.9.0
 */
final class QueryRecordSourceRenderer {

    private QueryRecordSourceRenderer() {

        // Not instantiable
    }

    /**
     * Renders every query request record the metadata implies, keyed by
     * qualified name.
     *
     * @param  queryConfig   the resolved query block
     * @param  metadata      the entity metadata
     * @param  processorName the canonical processor name stamped on the output
     * @return               the rendered sources, keyed by qualified name
     */
    static Map<String, String> render(
        final QueryConfig queryConfig, final EntityMetadata metadata, final String processorName) {

        final Map<String, String> rendered = new LinkedHashMap<>();
        final QueryConfig servable = BackendFilterShapes.servableOn(queryConfig, metadata);

        if (servable.enabled()) {

            renderQueryRequest(rendered, servable, processorName);

            if (servable.aggregateEnabled() || metadata.operations().hasAggregate()) {

                renderAggregateRequest(rendered, aggregateConfigFrom(servable, metadata), processorName);
            }
            return rendered;
        }

        if (metadata.operations().hasCount() || metadata.operations().hasAggregate()) {

            final QueryConfig synthetic = QueryConfig.countOnly(metadata.packageName(), metadata.entitySimpleName());
            renderQueryRequest(rendered, synthetic, processorName);

            if (metadata.operations().hasAggregate()) {

                renderAggregateRequest(rendered, syntheticAggregateConfig(metadata), processorName);
            }
            return rendered;
        }

        if (QuerySurfaces.ownedPage(metadata)) {

            // The owner-narrowed page runs through the same chain, which binds a typed (empty) filter request.
            renderQueryRequest(rendered, QuerySurfaces.effectiveConfig(metadata, queryConfig), processorName);
        }
        return rendered;
    }

    private static
        void renderQueryRequest(final Map<String, String> sink, final QueryConfig config, final String processorName) {

        final QueryRequestRecordGenerator generator = new QueryRequestRecordGenerator(config, processorName);
        sink.put(config.packageName() + '.' + config.filterRequestSimpleName(), generator.renderSource());
    }

    private static void renderAggregateRequest(
        final Map<String, String> sink, final QueryConfig config, final String processorName) {

        final AggregateRequestRecordGenerator generator = new AggregateRequestRecordGenerator(config, processorName);
        sink.put(config.packageName() + '.' + config.aggregateRequestSimpleName(), generator.renderSource());
    }

    private static QueryConfig aggregateConfigFrom(final QueryConfig queryConfig, final EntityMetadata metadata) {

        if (queryConfig.aggregateEnabled()) {

            return queryConfig;
        }
        return new QueryConfig(metadata.packageName(), metadata.entitySimpleName(), queryConfig.properties(),
            queryConfig.defaultExpand(), queryConfig.inverses(), queryConfig.filterEnabled(),
            queryConfig.countEnabled(), true, queryConfig.aggregable(), queryConfig.groupable(),
            queryConfig.hateoasEnabled(), queryConfig.cqrsEnabled(), false);
    }

    private static QueryConfig syntheticAggregateConfig(final EntityMetadata metadata) {

        return new QueryConfig(metadata.packageName(), metadata.entitySimpleName(), List.of(), List.of(), List.of(),
            false, false, true, Set.of(), Set.of(), false, false, false);
    }
}
