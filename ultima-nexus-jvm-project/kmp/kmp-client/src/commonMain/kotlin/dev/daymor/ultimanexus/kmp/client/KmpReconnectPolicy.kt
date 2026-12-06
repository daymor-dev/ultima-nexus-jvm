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

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * How a stream subscription reconnects after its connection is lost.
 *
 * The pause before a new attempt starts at [initialPause], is multiplied by [multiplier] after each failed attempt and
 * never exceeds [maxPause]; a connection the server accepted resets it. A pause the server asked for with a `retry`
 * field replaces [initialPause] for the next attempt, still capped by [maxPause].
 *
 * A failure that retrying cannot help — a rejected credential, a refused request — is not retried by default: the
 * subscription ends with that failure, which is how a sign-out or a revoked permission reaches the caller.
 *
 * ```kotlin
 * val policy = KmpReconnectPolicy(initialPause = 500.milliseconds, maxPause = 10.seconds, maxAttempts = 20)
 * ```
 *
 * @property initialPause the first pause before reconnecting.
 * @property maxPause the pause growth never exceeds.
 * @property multiplier the factor the pause grows by after each failed attempt.
 * @property maxAttempts how many failed attempts in a row end the subscription with the last failure, or `null` to try
 *   for as long as the subscription is collected. A connection the server accepted restarts the count.
 * @property timeouts the timeouts of the stream request. Unlike a call, a stream is meant to stay open and may be quiet
 *   for long, so by default only the connection attempt is bounded.
 * @property retryable decides whether a failure is worth another attempt.
 */
public data class KmpReconnectPolicy(
    val initialPause: Duration = 1.seconds,
    val maxPause: Duration = 30.seconds,
    val multiplier: Double = 2.0,
    val maxAttempts: Int? = null,
    val timeouts: KmpClientTimeouts =
        KmpClientTimeouts(readTimeout = Duration.INFINITE, requestTimeout = Duration.INFINITE),
    val retryable: (KmpFailure) -> Boolean = { failure -> failure.retryable },
) {

    init {
        require(!initialPause.isNegative()) { "initialPause must not be negative, was $initialPause" }
        require(maxPause >= initialPause) { "maxPause must not be below initialPause, was $maxPause" }
        require(multiplier >= 1.0) { "multiplier must be at least 1, was $multiplier" }
        require(maxAttempts == null || maxAttempts > 0) { "maxAttempts must be positive, was $maxAttempts" }
    }

    internal fun grown(pause: Duration): Duration = (pause * multiplier).coerceAtMost(maxPause)
}

/**
 * Where a stream subscription stands, reported to the caller as it changes.
 *
 * Lets a screen show "live" or fall back to polling while the stream is down, without owning the reconnect loop.
 */
public sealed interface KmpStreamConnection {

    /** The server accepted the stream; events follow. */
    public data object Connected : KmpStreamConnection

    /**
     * The connection is down and a new attempt follows after [pause].
     *
     * @property failure why it is down, or `null` when the server ended the stream cleanly.
     * @property attempt the number of failed attempts in a row, counting this one.
     * @property pause how long the subscription waits before the next attempt.
     */
    public data class Reconnecting(val failure: KmpFailure?, val attempt: Int, val pause: Duration) :
        KmpStreamConnection
}
