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

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Renders the bulk create of an entity's multiplatform client.
 *
 * <p>
 * The function is a thin call into the multiplatform runtime: it wraps the rows
 * and the caller's own names for them in the request envelope the generated
 * bulk endpoint binds, and reads the per-item answer. It exists so an offline
 * repository can send a run of queued creates in one request instead of one
 * request each. An entity that does not expose {@code SAVE_ALL} gets neither
 * the function nor its imports, and its offline repository sends creates one by
 * one.
 * </p>
 *
 * {@snippet :
 *
 * String function = KmpBulkSave.function(metadata, "/orders", "    ");
 *
 * // public suspend fun saveAll(items: List<OrderRequest>, clientIds: List<String>? = null,
 * //     idempotencyKey: String? = null): KmpBulkResult { ... }
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
final class KmpBulkSave {

    /** The path segment of the bulk endpoints, the framework's default for {@code ultima-nexus.bulk.path-segment}. */
    private static final String BULK_PATH = "/bulk";

    /** The runtime types the function is written in. */
    private static final String RUNTIME_IMPORTS = """
                                                  import {runtime}.KmpBulkRequest
                                                  import {runtime}.KmpBulkResult
                                                  import {runtime}.KmpClientException
                                                  """.stripIndent();

    /** The function, as it lands in the client class. */
    private static final String TEMPLATE
        = """
          /**
           * Creates many `{entity}` rows in one request.
           *
           * Each item is created on its own: the answer has one outcome per item, so a refused row does not hide the
           * rows that were accepted. [clientIds] names the items; the answer repeats each name on its outcome, which
           * is how a caller learns the identity the server gave a row it had queued under a name of its own.
           * [idempotencyKey] names the request: sent again with the same key, a request the server already ran is
           * answered from its record instead of creating the rows twice.
           */
          public suspend fun saveAll(
              items: List<{request}>,
              clientIds: List<String>? = null,
              idempotencyKey: String? = null,
          ): KmpBulkResult {
              val request = KmpClientRequest(
                  method = KmpHttpMethod.POST,
                  service = SERVICE,
                  pathTemplate = "{path}",
                  headers = idempotencyKeyHeaders(idempotencyKey),
                  body = encodedBody(KmpBulkRequest(items, clientIds)),
              )
              return transport.sendForObject<KmpBulkResult>(request)
                  ?: throw KmpClientException("The server answered a bulk save with no body")
          }
          """.stripIndent();

    /** The runtime package the types live in. */
    private static final String RUNTIME = "dev.daymor.ultimanexus.kmp.client";

    private KmpBulkSave() {

        // Not instantiable
    }

    /**
     * Whether the entity's generated server surface accepts a bulk create.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved bulk configuration.
     * @return          {@code true} when {@code SAVE_ALL} is exposed and the entity exposes a create at all.
     */
    static boolean offered(final EntityMetadata metadata, final BulkConfig bulk) {

        return bulk.operations().contains(BulkOperation.SAVE_ALL) && metadata.operations().exposesSave();
    }

    /**
     * The client capabilities including the bulk create when the entity's server surface has one.
     *
     * @param  metadata     the entity.
     * @param  bulk         the resolved bulk configuration.
     * @param  capabilities the capabilities the entity declared.
     * @return              the capabilities the generated client and offline repository are written against.
     */
    static ClientCapabilities capabilitiesFor(
        final EntityMetadata metadata, final BulkConfig bulk, final ClientCapabilities capabilities) {

        if (offered(metadata, bulk)) {

            return capabilities.withBulkSave();
        }
        return capabilities;
    }

    /**
     * The runtime imports of the function.
     *
     * @param  enabled whether the client offers a bulk create.
     * @return         the import lines, or an empty string when it does not.
     */
    static String imports(final boolean enabled) {

        if (!enabled) {

            return "";
        }
        return RUNTIME_IMPORTS.replace("{runtime}", RUNTIME);
    }

    /**
     * The bulk create function, preceded by a blank line.
     *
     * @param  metadata     the entity the client is generated for.
     * @param  resourceBase the entity's resource path.
     * @param  indent       the indent of a member of the client class.
     * @return              the function source.
     */
    static String function(final EntityMetadata metadata, final String resourceBase, final String indent) {

        final String source = TEMPLATE.replace("{entity}", metadata.entitySimpleName())
            .replace("{request}", KotlinTypeNames.render(DomainTypes.requestOf(metadata)))
            .replace("{path}", resourceBase + BULK_PATH);

        return source.lines().map(line -> indented(line, indent)).collect(Collectors.joining("\n", "\n", "\n"));
    }

    private static String indented(final String line, final String indent) {

        if (line.isEmpty()) {

            return line;
        }
        return indent + line;
    }
}
