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

import io.ktor.client.plugins.HttpTimeoutConfig
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * How long a multiplatform client waits on a service before reporting a timeout.
 *
 * The multiplatform peer of the JVM clients' per-service `connect-timeout` / `read-timeout` properties. A multiplatform
 * application has no Spring environment to bind them from, so it sets them in code: once for the whole client through
 * [kmpHttpClient], and per logical service through [KtorClientTransport]'s `serviceTimeouts`.
 *
 * The defaults are short on purpose. The engines' own defaults run into tens of seconds, which on a phone whose backend
 * is down means a spinner long enough that the application reads as frozen — the person has decided it is broken before
 * the honest message arrives. A server that has not answered in a few seconds is not about to, so waiting longer buys
 * nothing.
 *
 * ```kotlin
 * val transport = KtorClientTransport(
 *     httpClient = kmpHttpClient(OkHttp, timeouts = KmpClientTimeouts(readTimeout = 3.seconds)),
 *     baseUrls = mapOf("reports" to "https://reports.example.com"),
 *     serviceTimeouts = mapOf("reports" to KmpClientTimeouts(requestTimeout = 60.seconds)),
 * )
 * ```
 *
 * @property connectTimeout how long to wait for a connection before reporting the server unreachable. A TCP connection
 *   either establishes in milliseconds or is not going to: a refused port answers immediately.
 * @property readTimeout how long the connection may stay silent while the response is awaited or arriving — the
 *   equivalent of the JVM clients' `read-timeout`.
 * @property requestTimeout the ceiling on a whole call. Higher than the others because it also bounds a large download,
 *   where the bytes are arriving and the person can see progress.
 */
public data class KmpClientTimeouts(
    val connectTimeout: Duration = DEFAULT_CONNECT_TIMEOUT,
    val readTimeout: Duration = DEFAULT_READ_TIMEOUT,
    val requestTimeout: Duration = DEFAULT_REQUEST_TIMEOUT,
) {

    init {
        require(connectTimeout.isPositive()) { "connectTimeout must be positive, was $connectTimeout" }
        require(readTimeout.isPositive()) { "readTimeout must be positive, was $readTimeout" }
        require(requestTimeout.isPositive()) { "requestTimeout must be positive, was $requestTimeout" }
    }

    /** The defaults every client and service starts from. */
    public companion object {

        /** The connect timeout a client or service gets when it sets none. */
        public val DEFAULT_CONNECT_TIMEOUT: Duration = 2.seconds

        /** The read timeout a client or service gets when it sets none. */
        public val DEFAULT_READ_TIMEOUT: Duration = 5.seconds

        /** The whole-call timeout a client or service gets when it sets none. */
        public val DEFAULT_REQUEST_TIMEOUT: Duration = 10.seconds
    }
}

/** Copies the given timeouts onto a Ktor timeout configuration, client-wide or for one request. */
internal fun HttpTimeoutConfig.applyTimeouts(timeouts: KmpClientTimeouts) {
    connectTimeoutMillis = timeouts.connectTimeout.inWholeMilliseconds
    socketTimeoutMillis = timeouts.readTimeout.inWholeMilliseconds
    requestTimeoutMillis = timeouts.requestTimeout.inWholeMilliseconds
}
