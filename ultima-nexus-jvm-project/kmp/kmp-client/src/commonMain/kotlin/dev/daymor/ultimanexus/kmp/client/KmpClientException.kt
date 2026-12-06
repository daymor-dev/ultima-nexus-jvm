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

/**
 * Raised when a multiplatform client request cannot be completed.
 *
 * Covers both a misconfigured transport — a service with no base URL — and a request the server rejected. Generated
 * clients never catch this: an application decides how a failed call surfaces in its UI, and swallowing it in generated
 * code would take that decision away.
 *
 * **The [message] is for a developer, not for a screen.** It carries status codes, server bodies and parser detail
 * precisely because those are what make a failure diagnosable — and precisely why none of it may be rendered. The
 * user-facing half is [failure], whose [KmpFailure.kind] a screen maps to a sentence. Anything that renders `message`
 * is a defect.
 *
 * Open so a failure that never left the device can travel the same channel: a file picker that refuses an oversized
 * file raises a subclass, and every screen already catching this type shows it without a second `catch`.
 *
 * ```kotlin
 * val company = try {
 *     client.findById(id)
 * } catch (rejected: KmpClientException) {
 *     logger.log(rejected.message.orEmpty())
 *     show(rejected.failure.userMessage())
 *     null
 * }
 * ```
 *
 * @param message the developer's account of what failed. Log it; never show it.
 * @param failure the same failure in renderable terms. A request the server answered carries the answer itself:
 *   [status] is the HTTP status, [problem] the parsed RFC 9457 document (its [KmpProblem.code] and extension members
 *   such as `resumeAt`) and [retryAfter] the delay of a `Retry-After` header. A failure that never reached the server
 *   leaves all three `null`.
 * @param status the HTTP status of the response, or `null` when no response arrived.
 * @param problem the response's problem document, or `null` when it carried none.
 * @param retryAfter the `Retry-After` delay in seconds, or `null` when absent or given as an HTTP date.
 * @param cause the underlying failure, kept so a stack trace still names the engine-level problem — a DNS miss, a TLS
 *   refusal — behind it.
 */
public open class KmpClientException(
    message: String,
    public val failure: KmpFailure = KmpFailure(KmpFailureKind.UNKNOWN, message),
    cause: Throwable? = null,
    public val status: Int? = null,
    public val problem: KmpProblem? = null,
    public val retryAfter: Duration? = null,
) : RuntimeException(message, cause) {

    /** The problem's machine-readable code, or `null`. */
    public val problemCode: String?
        get() = problem?.code
}
