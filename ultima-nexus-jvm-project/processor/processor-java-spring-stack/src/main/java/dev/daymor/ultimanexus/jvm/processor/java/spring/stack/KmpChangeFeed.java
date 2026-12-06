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

import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Renders the live change-feed subscription of an {@code @ExposeStream}
 * entity's multiplatform client.
 *
 * <p>
 * The subscription is a thin call into the multiplatform runtime
 * ({@code changeFeed}), which owns the server-sent-events reader, the
 * reconnection with backoff and the {@code Last-Event-ID} resume. What the
 * entity contributes is only the path of its stream endpoint and the type of
 * the snapshot a created or updated change carries, so an entity without a
 * stream gets no function and no import.
 * </p>
 *
 * {@snippet :
 *
 * String function = KmpChangeFeed.function(metadata, "/orders", "    ");
 *
 * // public fun changes(reconnect: KmpReconnectPolicy = ..., ...): Flow<KmpChange<OrderEntity>> = ...
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
final class KmpChangeFeed {

    /** The path segment the generated stream controller adds to the resource path. */
    private static final String STREAM_PATH = "/stream";

    /** The runtime types the subscription is written in. */
    private static final String TYPE_IMPORTS = """
                                               import {runtime}.KmpChange
                                               import {runtime}.KmpReconnectPolicy
                                               import {runtime}.KmpStreamConnection
                                               """.stripIndent();

    /** The imports of the subscription that sort after the runtime's other types. */
    private static final String FLOW_IMPORTS = """
                                               import {runtime}.changeFeed
                                               import kotlinx.coroutines.flow.Flow
                                               """.stripIndent();

    /** The subscription, as it lands in the client class. */
    private static final String TEMPLATE
        = """
          /**
           * Subscribes to the live change feed of `{entity}`.
           *
           * The flow is cold: each collection opens a connection through the transport, so the base URL and the
           * credential are the transport's own, and cancelling the collector closes it. A lost connection is
           * reopened as [reconnect] describes, resuming from the last change seen; a [KmpChange.Resync] means
           * changes may have been missed and the caller reloads the entity.
           *
           * @param reconnect how to reconnect after the connection is lost.
           * @param resumeFrom the sequence to resume after on the first connection, when the caller kept one.
           * @param onConnection told when the stream is connected and when it is lost.
           * @return the changes, in order, across reconnections.
           */
          public fun changes(
              reconnect: KmpReconnectPolicy = KmpReconnectPolicy(),
              resumeFrom: String? = null,
              onConnection: (KmpStreamConnection) -> Unit = {},
          ): Flow<KmpChange<{type}>> =
              transport.changeFeed<{type}>(
                  request = KmpClientRequest(
                      method = KmpHttpMethod.GET,
                      service = SERVICE,
                      pathTemplate = "{path}",
                  ),
                  policy = reconnect,
                  resumeFrom = resumeFrom,
                  onConnection = onConnection,
              )
          """.stripIndent();

    /** The package the multiplatform client runtime lives in. */
    private static final String RUNTIME = "dev.daymor.ultimanexus.kmp.client";

    private KmpChangeFeed() {

        // Not instantiable
    }

    /**
     * The runtime type imports of the subscription.
     *
     * @param  metadata the entity the client is generated for.
     * @return          the import lines, or an empty string when the entity has no stream.
     */
    static String typeImports(final EntityMetadata metadata) {

        if (!declared(metadata)) {

            return "";
        }
        return withRuntime(TYPE_IMPORTS);
    }

    /**
     * The imports of the subscription that follow the runtime's other types.
     *
     * @param  metadata the entity the client is generated for.
     * @return          the import lines, or an empty string when the entity has no stream.
     */
    static String flowImports(final EntityMetadata metadata) {

        if (!declared(metadata)) {

            return "";
        }
        return withRuntime(FLOW_IMPORTS);
    }

    /**
     * The subscription function, preceded by a blank line.
     *
     * @param  metadata     the entity the client is generated for.
     * @param  resourceBase the path of the entity's resource, which the stream endpoint hangs off.
     * @param  indent       the indentation of a member of the client class.
     * @return              the function source, or an empty string when the entity has no stream.
     */
    static String function(final EntityMetadata metadata, final String resourceBase, final String indent) {

        if (!declared(metadata)) {

            return "";
        }
        final String source = TEMPLATE.replace("{entity}", metadata.entitySimpleName())
            .replace("{type}", KotlinTypeNames.render(DomainTypes.responseOf(metadata)))
            .replace("{path}", resourceBase + STREAM_PATH);

        return source.lines().map(line -> indented(line, indent)).collect(Collectors.joining("\n", "\n", "\n"));
    }

    private static String withRuntime(final String template) {

        return template.replace("{runtime}", RUNTIME);
    }

    private static boolean declared(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasStreamInput();
    }

    private static String indented(final String line, final String indent) {

        if (line.isEmpty()) {

            return line;
        }
        return indent + line;
    }
}
