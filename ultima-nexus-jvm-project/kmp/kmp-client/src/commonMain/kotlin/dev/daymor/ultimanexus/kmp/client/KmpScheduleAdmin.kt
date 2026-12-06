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

import kotlinx.serialization.Serializable

/**
 * What the start route of a schedule run answers — the multiplatform mirror of the server's `RunStartedView`.
 *
 * The route never waits for the run: it answers `202` at once with the run to follow and the first report.
 *
 * @property run the run to follow.
 * @property report where the run stands at the start.
 */
@Serializable public data class KmpScheduleStarted(public val run: KmpRunRef, public val report: KmpRunReport)

/**
 * The operator's calls on the schedules of a server that wires them: list, run now and start a run to follow.
 *
 * It calls `GET <adminPath>/schedules`, `POST <adminPath>/schedules/{name}/run` and `POST
 * <adminPath>/schedules/{name}/runs` through the same [KmpClientTransport] as every other call, so the credential, the
 * logging and the failure translation of the application's transport apply. The routes are the operator's: a caller
 * without the role is answered `403` and the transport throws its [KmpClientException].
 *
 * ```kotlin
 * val admin = KmpScheduleAdmin(transport, service = "api")
 * val started = admin.start("ai-enrichment-sweep:track-tags")
 * KmpRunFollower(KmpRunProgressAdmin(transport, "api")).follow(started.run).collect { render(it) }
 * ```
 *
 * @property transport the transport the requests go through.
 * @property service the logical service the transport resolves to the server's base URL.
 * @property adminPath the server's `ultima-nexus.admin.path`, starting with a slash.
 */
public class KmpScheduleAdmin(
    private val transport: KmpClientTransport,
    private val service: String,
    private val adminPath: String = DEFAULT_ADMIN_PATH,
) {

    /**
     * Lists the registered schedules with their last run.
     *
     * @return the schedules in registration order.
     */
    public suspend fun list(): List<KmpSchedule> =
        checkNotNull(
            transport.sendForObject<List<KmpSchedule>>(
                KmpClientRequest(method = KmpHttpMethod.GET, service = service, pathTemplate = "$adminPath/schedules")
            )
        ) {
            "The server answered no body."
        }

    /**
     * Runs a schedule now and waits for it, up to the server's run timeout.
     *
     * A run that outlasts the wait is answered `202` without the run's own view: use [start] to follow such a run.
     *
     * @param name the schedule name.
     * @return the finished run, with what it did.
     */
    public suspend fun runNow(name: String): KmpScheduleRun =
        checkNotNull(
            transport.sendForObject<KmpScheduleRun>(
                KmpClientRequest(
                    method = KmpHttpMethod.POST,
                    service = service,
                    pathTemplate = "$adminPath/schedules/{name}/run",
                    pathVariables = mapOf("name" to name),
                )
            )
        ) {
            "The server answered no body."
        }

    /**
     * Starts a run and answers at once, so a screen can follow it.
     *
     * @param name the schedule name.
     * @return the run to follow and where it stands.
     */
    public suspend fun start(name: String): KmpScheduleStarted =
        checkNotNull(
            transport.sendForObject<KmpScheduleStarted>(
                KmpClientRequest(
                    method = KmpHttpMethod.POST,
                    service = service,
                    pathTemplate = "$adminPath/schedules/{name}/runs",
                    pathVariables = mapOf("name" to name),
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
