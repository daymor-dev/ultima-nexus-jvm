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

package dev.daymor.ultimanexus.kmp.client

/**
 * The operator's calls that have the AI redo rows that already have a value: the enrichment sources and the embedding
 * collections of a server that wires them.
 *
 * It calls `POST <adminPath>/enrichment/{source}/reprocess` and `POST <adminPath>/embeddings/{collection}/reprocess`
 * through the same [KmpClientTransport] as every other call, so the credential, the logging and the failure translation
 * of the application's transport apply. The routes are the operator's: a caller without the role is answered `403` and
 * the transport throws its [KmpClientException]. Reprocess spends model calls: ask the user before calling it, and show
 * the answer's counts.
 *
 * ```kotlin
 * val admin = KmpReprocessAdmin(transport, service = "api")
 * val result = admin.reprocessEnrichment("track-tags", KmpReprocessRequest.ofIds(listOf("42")))
 * ```
 *
 * @property transport the transport the requests go through.
 * @property service the logical service the transport resolves to the server's base URL.
 * @property adminPath the server's `ultima-nexus.admin.path`, starting with a slash.
 */
public class KmpReprocessAdmin(
    private val transport: KmpClientTransport,
    private val service: String,
    private val adminPath: String = DEFAULT_ADMIN_PATH,
) {

    /**
     * Has the AI redo rows of an enrichment source, whatever their current value.
     *
     * @param source the enrichment source name.
     * @param request the rows to redo.
     * @return what the server queued.
     */
    public suspend fun reprocessEnrichment(source: String, request: KmpReprocessRequest): KmpReprocessResult =
        reprocess("enrichment", source, request)

    /**
     * Has the embedding indexer embed rows of a collection again, whatever their vector says.
     *
     * @param collection the embedding collection name.
     * @param request the rows to embed again; [KmpReprocessRequest.includeReverted] does not apply and is not sent.
     * @return what the server queued.
     */
    public suspend fun reprocessEmbedding(collection: String, request: KmpReprocessRequest): KmpReprocessResult =
        reprocess("embeddings", collection, request.copy(includeReverted = false))

    private suspend fun reprocess(kind: String, name: String, request: KmpReprocessRequest): KmpReprocessResult =
        checkNotNull(
            transport.sendForObject<KmpReprocessResult>(
                KmpClientRequest(
                    method = KmpHttpMethod.POST,
                    service = service,
                    pathTemplate = "$adminPath/$kind/{name}/reprocess",
                    pathVariables = mapOf("name" to name),
                    body = encodedBody(request),
                )
            )
        ) {
            "The server answered no body."
        }

    public companion object {

        /** The admin path of a server that does not configure `ultima-nexus.admin.path`. */
        public const val DEFAULT_ADMIN_PATH: String = "/admin"
    }
}
