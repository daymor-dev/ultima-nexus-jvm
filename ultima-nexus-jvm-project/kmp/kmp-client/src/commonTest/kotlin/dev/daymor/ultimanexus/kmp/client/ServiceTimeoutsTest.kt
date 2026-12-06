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

package dev.daymor.ultimanexus.kmp.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest

/**
 * Timeouts configured per client and per logical service, the multiplatform peer of the JVM clients' `connect-timeout`
 * / `read-timeout` properties.
 *
 * The timeouts a call is sent with are read off the request the engine receives, so these tests prove what actually
 * reaches the platform engine rather than what the transport was given.
 */
class ServiceTimeoutsTest {

    @Test
    fun shouldSendTheServiceTimeoutsWhenTheServiceHasItsOwn() = runTest {
        val received = mutableListOf<HttpTimeoutConfig?>()
        val transport = transport(received, serviceTimeouts = mapOf(SERVICE to SERVICE_TIMEOUTS))

        transport.send(listRequest())

        assertEquals(listOf(millisOf(SERVICE_TIMEOUTS)), received.map { config -> config?.let { millisOf(it) } })
    }

    @Test
    fun shouldSendTheClientTimeoutsWhenTheServiceHasNoneOfItsOwn() = runTest {
        val received = mutableListOf<HttpTimeoutConfig?>()
        val transport = transport(received, serviceTimeouts = mapOf("reports" to SERVICE_TIMEOUTS))

        transport.send(listRequest())

        assertEquals(listOf(millisOf(KmpClientTimeouts())), received.map { config -> config?.let { millisOf(it) } })
    }

    @Test
    fun shouldRejectServiceTimeoutsWhenTheClientCannotApplyThem() {
        // Ktor would otherwise drop the whole-call ceiling silently rather than fail.
        assertFailsWith<IllegalArgumentException> {
            KtorClientTransport(
                httpClient = HttpClient(MockEngine { respond("", HttpStatusCode.OK) }),
                baseUrls = mapOf(SERVICE to BASE_URL),
                serviceTimeouts = mapOf(SERVICE to SERVICE_TIMEOUTS),
            )
        }
    }

    @Test
    fun shouldRejectATimeoutThatIsNotPositive() {
        assertFailsWith<IllegalArgumentException> { KmpClientTimeouts(readTimeout = Duration.ZERO) }
    }

    private fun transport(
        received: MutableList<HttpTimeoutConfig?>,
        serviceTimeouts: Map<String, KmpClientTimeouts>,
    ): KtorClientTransport =
        KtorClientTransport(
            httpClient =
                kmpHttpClient(
                    MockEngine { request ->
                        received += request.getCapabilityOrNull(HttpTimeoutCapability)
                        respond("", HttpStatusCode.OK)
                    }
                ),
            baseUrls = mapOf(SERVICE to BASE_URL),
            serviceTimeouts = serviceTimeouts,
        )

    private fun listRequest(): KmpClientRequest =
        KmpClientRequest(method = KmpHttpMethod.GET, service = SERVICE, pathTemplate = "/companies")

    private fun millisOf(config: HttpTimeoutConfig): List<Long?> =
        listOf(config.connectTimeoutMillis, config.socketTimeoutMillis, config.requestTimeoutMillis)

    private fun millisOf(timeouts: KmpClientTimeouts): List<Long?> =
        listOf(
            timeouts.connectTimeout.inWholeMilliseconds,
            timeouts.readTimeout.inWholeMilliseconds,
            timeouts.requestTimeout.inWholeMilliseconds,
        )

    private companion object {

        private const val SERVICE = "companies"

        private const val BASE_URL = "https://api.example.com"

        private val SERVICE_TIMEOUTS =
            KmpClientTimeouts(connectTimeout = 1.seconds, readTimeout = 3.seconds, requestTimeout = 60.seconds)
    }
}
