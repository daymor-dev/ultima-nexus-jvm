/*
 * Copyright (C) 2026 daymor.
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

/**
 * Renders the {@code aggregate} operation of an entity's multiplatform client.
 *
 * <p>
 * The operation takes typed projections and group-by fields - the entity's {@link KmpAggregationGenerator} enums -
 * plus the same filters as the paged list, and answers rows read back by those same projections. It is network only:
 * the server computes the answer when called, nothing is cached or queued, and without a network the call fails like
 * every other read.
 * </p>
 *
 * {@snippet :
 *
 * String function = KmpAggregateOperation.function(metadata, queryConfig, "    ", "/play-events");
 *
 * // public suspend fun aggregate(
 * //     projections: List<KmpAggregateProjection<PlayEventAggregateField>>,
 * //     groupBy: List<PlayEventGroupField> = emptyList(),
 * //     ...
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
final class KmpAggregateOperation {

    /** The start of an import line from the client runtime. */
    private static final String IMPORT_PREFIX = "import dev.daymor.ultimanexus.kmp.client.";

    /** The path segment of the aggregate endpoint below the resource. */
    private static final String AGGREGATE_PATH = "/aggregate";

    /** The type a projection list holds when the entity names no aggregable field: only the row count fits. */
    private static final String NO_FIELD = "Nothing";

    /**
     * The documentation of the operation, each line opened by the indent placeholder.
     *
     * <p>
     * Kept as one template so the emitted comment reads here as it lands on disk.
     * </p>
     */
    private static final String DOC
        = """

          {indent}/**
          {indent} * Computes the projections over the rows the filters match, one row per distinct group-by value.
          {indent} *
          {indent} * Network only: the server computes the answer when called and nothing is cached or queued,
          {indent} * so without a network the call throws a KmpClientException whose failure is OFFLINE.
          {indent} */
          """;

    /** A comma and a newline. */
    private static final String COMMA_LINE = ",\n";

    private KmpAggregateOperation() {

        // Not instantiable
    }

    /**
     * Renders the runtime type imports the operation needs, sorted before the client's own type imports.
     *
     * @param  metadata    the entity.
     * @param  queryConfig the entity's query configuration.
     * @return             the import lines, or an empty string when the entity has no aggregate.
     */
    static String typeImports(final EntityMetadata metadata, final QueryConfig queryConfig) {

        return GeneratedFragments.onlyIf(ClientAggregateSurface.of(metadata, queryConfig).isPresent(),
            IMPORT_PREFIX
                + "KmpAggregateProjection\n"
                + IMPORT_PREFIX
                + "KmpAggregateQuery\n"
                + IMPORT_PREFIX
                + "KmpAggregateRow\n");
    }

    /**
     * Renders the runtime function import the operation needs.
     *
     * @param  metadata    the entity.
     * @param  queryConfig the entity's query configuration.
     * @return             the import line, or an empty string when the entity has no aggregate.
     */
    static String functionImports(final EntityMetadata metadata, final QueryConfig queryConfig) {

        return GeneratedFragments.onlyIf(ClientAggregateSurface.of(metadata, queryConfig).isPresent(),
            IMPORT_PREFIX + "sendForAggregate\n");
    }

    /**
     * Renders the operation.
     *
     * @param  metadata     the entity.
     * @param  queryConfig  the entity's query configuration.
     * @param  indent       the indent of one nesting level.
     * @param  resourceBase the path the entity's operations hang off.
     * @return              the function, preceded by a blank line, or an empty string when the entity has no
     *                      aggregate.
     */
    static String function(
        final EntityMetadata metadata, final QueryConfig queryConfig, final String indent, final String resourceBase) {

        final Optional<ClientAggregateSurface> surface = ClientAggregateSurface.of(metadata, queryConfig);

        if (surface.isEmpty()) {

            return "";
        }
        final ClientOperationDescriptor operation = descriptor(surface.get());
        final String body = indent + indent;
        final String argument = body + indent;
        final StringBuilder function = new StringBuilder(DOC.replace("{indent}", indent)).append(indent)
            .append("public suspend fun aggregate(\n");

        for (final String parameter: parameters(metadata, surface.get(), operation)) {

            function.append(body).append(parameter).append(COMMA_LINE);
        }
        function.append(indent)
            .append("): List<KmpAggregateRow> {\n")
            .append(body)
            .append("val query = KmpAggregateQuery(projections")
            .append(GeneratedFragments.onlyIf(!surface.get().groupable().isEmpty(), ", groupBy"))
            .append(")\n")
            .append(body)
            .append("val request = KmpClientRequest(\n")
            .append(argument)
            .append("method = KmpHttpMethod.GET,\n")
            .append(argument)
            .append("service = SERVICE,\n")
            .append(argument)
            .append("pathTemplate = \"")
            .append(resourceBase)
            .append(AGGREGATE_PATH)
            .append("\",\n");
        final List<String> queryEntries = new ArrayList<>();
        queryEntries.add("query.parameters");
        queryEntries.addAll(KmpQueryParameters.entries(operation));
        KmpRequestMaps.appendOptional(function, "queryParameters", queryEntries);
        return function.append(body)
            .append(")\n")
            .append(body)
            .append("return transport.sendForAggregate(request, query)\n")
            .append(indent)
            .append("}\n")
            .toString();
    }

    private static List<String> parameters(
        final EntityMetadata metadata, final ClientAggregateSurface surface,
        final ClientOperationDescriptor operation) {

        final List<String> parameters = new ArrayList<>();
        String fieldType = NO_FIELD;

        if (!surface.aggregable().isEmpty()) {

            fieldType = KmpAggregationGenerator.fieldTypeName(metadata);
        }
        parameters.add("projections: List<KmpAggregateProjection<" + fieldType + ">>");

        if (!surface.groupable().isEmpty()) {

            parameters.add("groupBy: List<" + KmpAggregationGenerator.groupTypeName(metadata) + "> = emptyList()");
        }

        for (final ClientParameter parameter: KmpQueryParameters.distinctQueryParameters(operation)) {

            parameters.add(KmpQueryParameters.declaration(parameter.name(), parameter.type()));
        }
        return parameters;
    }

    private static ClientOperationDescriptor descriptor(final ClientAggregateSurface surface) {

        return new ClientOperationDescriptor("aggregate", "GET", AGGREGATE_PATH, List.of(), surface.filters(), null,
            null, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }
}
