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
 * Reads where a run stands, through the application's transport.
 *
 * It calls `GET <adminPath>/{group}/{name}/runs/{id}` for the [KmpRunRef] a start route answered: the group is
 * `schedules`, `enrichment` or `embeddings` by the kind of run. The route is the operator's: a caller without the role
 * is answered `403`, an unknown, expired or foreign run `404`, and the transport throws its [KmpClientException]. To
 * follow a run until it ends, use [KmpRunFollower].
 *
 * ```kotlin
 * val report = KmpRunProgressAdmin(transport, service = "api").read(run)
 * ```
 *
 * @property transport the transport the requests go through.
 * @property service the logical service the transport resolves to the server's base URL.
 * @property adminPath the server's `ultima-nexus.admin.path`, starting with a slash.
 */
public class KmpRunProgressAdmin(
    private val transport: KmpClientTransport,
    private val service: String,
    private val adminPath: String = DEFAULT_ADMIN_PATH,
) {

    /**
     * Reads where a run stands now.
     *
     * @param run the run a start route answered.
     * @return the report.
     * @throws IllegalArgumentException for a kind of run this client has no route group for.
     */
    public suspend fun read(run: KmpRunRef): KmpRunReport =
        checkNotNull(
            transport.sendForObject<KmpRunReport>(
                KmpClientRequest(
                    method = KmpHttpMethod.GET,
                    service = service,
                    pathTemplate = "$adminPath/${groupOf(run.kind)}/{name}/runs/{id}",
                    pathVariables = mapOf("name" to run.name, "id" to run.id),
                )
            )
        ) {
            "The server answered no body."
        }

    public companion object {

        /** The admin path of a server that does not configure `ultima-nexus.admin.path`. */
        public const val DEFAULT_ADMIN_PATH: String = "/admin"

        /**
         * The route group that follows a kind of run.
         *
         * @param kind `SCHEDULE`, `ENRICHMENT` or `EMBEDDING`.
         * @return `schedules`, `enrichment` or `embeddings`.
         * @throws IllegalArgumentException for any other kind.
         */
        public fun groupOf(kind: String): String =
            when (kind) {
                "SCHEDULE" -> "schedules"
                "ENRICHMENT" -> "enrichment"
                "EMBEDDING" -> "embeddings"
                else -> throw IllegalArgumentException("Unknown kind of run: $kind")
            }
    }
}
