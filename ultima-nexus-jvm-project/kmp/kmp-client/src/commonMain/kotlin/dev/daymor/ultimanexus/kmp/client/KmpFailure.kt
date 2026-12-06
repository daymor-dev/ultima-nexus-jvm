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

/**
 * What went wrong, in the only terms a screen is allowed to show.
 *
 * A closed set rather than a message, because a message is a string and a string cannot be trusted: the moment a screen
 * renders one, every stack trace, SQL fragment, internal host name and server-side detail on the path to it becomes
 * user-facing. A person reading "Unexpected JSON token at offset 0" or "Request GET /tracks failed with 401" learns
 * nothing they can act on, while a stranger reading it over their shoulder may learn something worth knowing.
 *
 * Every value here answers the only question a person actually has — *what do I do now?* — so a renderer maps each to a
 * sentence and cannot render anything else. The developer's version of the same failure travels separately, on
 * [KmpClientException.technicalDetail], which goes to a log and never to a screen.
 *
 * ```kotlin
 * when (failure.kind) {
 *     KmpFailureKind.OFFLINE -> banner("You appear to be offline.")
 *     else -> banner(failure.userMessage())
 * }
 * ```
 */
public enum class KmpFailureKind {

    /** The device could not reach the server at all. */
    OFFLINE,

    /** The server took too long to answer. */
    TIMEOUT,

    /** The credential is missing, expired, or was rejected. */
    UNAUTHENTICATED,

    /** The account is known but is not allowed to do this. */
    FORBIDDEN,

    /** What was asked for is not there — deleted, or never existed. */
    NOT_FOUND,

    /** The submitted values were refused. Field-level detail travels separately. */
    INVALID,

    /** Someone else changed the record first. */
    CONFLICT,

    /** Too many requests in too short a time. */
    THROTTLED,

    /** The server failed, or answered with something this client cannot read. */
    SERVER_ERROR,

    /** Nothing above fits. Deliberately last, and deliberately vague to a user. */
    UNKNOWN;

    public companion object {

        /**
         * The kind an HTTP status stands for.
         *
         * The status is the server's own classification, so it is the most reliable signal there is; a body is not,
         * because its shape differs per backend and a client that parsed one would break on the next. `422` joins `400`
         * because the framework's own REST layer answers a rejected write with it, and so do `413` and `415` for an
         * upload over the limit or of a type the entity does not accept; `410` joins `404`, and `408` and `504` are the
         * server giving up waiting. Anything from `500` on is the server's fault, and anything else -- a success, a
         * redirect, a status nobody mapped, or none at all -- is [UNKNOWN], never a guess.
         *
         * ```kotlin
         * KmpFailure(KmpFailureKind.ofHttpStatus(refusal.status), refusal.detail)
         * ```
         *
         * @param status the HTTP status, or `null` when the answer carried none.
         * @return the kind a screen may render for it.
         */
        public fun ofHttpStatus(status: Int?): KmpFailureKind =
            when (status) {
                HTTP_UNAUTHORIZED -> UNAUTHENTICATED
                HTTP_FORBIDDEN -> FORBIDDEN
                HTTP_NOT_FOUND,
                HTTP_GONE -> NOT_FOUND
                HTTP_BAD_REQUEST,
                HTTP_PAYLOAD_TOO_LARGE,
                HTTP_UNSUPPORTED_MEDIA_TYPE,
                HTTP_UNPROCESSABLE -> INVALID
                HTTP_CONFLICT,
                HTTP_PRECONDITION_FAILED -> CONFLICT
                HTTP_TOO_MANY_REQUESTS -> THROTTLED
                HTTP_REQUEST_TIMEOUT,
                HTTP_GATEWAY_TIMEOUT -> TIMEOUT
                null -> UNKNOWN
                else -> if (status >= HTTP_SERVER_ERROR_FLOOR) SERVER_ERROR else UNKNOWN
            }
    }
}

private const val HTTP_BAD_REQUEST: Int = 400
private const val HTTP_UNAUTHORIZED: Int = 401
private const val HTTP_FORBIDDEN: Int = 403
private const val HTTP_NOT_FOUND: Int = 404
private const val HTTP_REQUEST_TIMEOUT: Int = 408
private const val HTTP_CONFLICT: Int = 409
private const val HTTP_GONE: Int = 410
private const val HTTP_PRECONDITION_FAILED: Int = 412
private const val HTTP_PAYLOAD_TOO_LARGE: Int = 413
private const val HTTP_UNSUPPORTED_MEDIA_TYPE: Int = 415
private const val HTTP_UNPROCESSABLE: Int = 422
private const val HTTP_TOO_MANY_REQUESTS: Int = 429
private const val HTTP_GATEWAY_TIMEOUT: Int = 504

/** The status at which a failure stops being the caller's fault. */
private const val HTTP_SERVER_ERROR_FLOOR: Int = 500

/**
 * One failure, carrying a user-facing half and a developer-facing half.
 *
 * The split is the whole point. [kind] is what a screen renders; [technicalDetail] is what a log records. Keeping them
 * in one object means the developer detail is never *lost* — the usual reason a codebase ends up showing raw messages —
 * while making it impossible to render by accident, because a screen has no string to reach for.
 *
 * @property kind what went wrong, in renderable terms.
 * @property technicalDetail the developer's version: status codes, parser messages, server bodies. Log it; never show
 *   it.
 * @property retryable whether trying the same thing again could plausibly work.
 */
public data class KmpFailure(
    val kind: KmpFailureKind,
    val technicalDetail: String? = null,
    val retryable: Boolean = kind.isRetryable(),
)

/**
 * Whether repeating the request could plausibly succeed.
 *
 * Drives whether a screen offers "Try again": offering it for a rejected credential or a refused value trains people to
 * press a button that cannot help, which is worse than not offering it.
 *
 * @return `true` when a retry is worth offering.
 */
public fun KmpFailureKind.isRetryable(): Boolean =
    when (this) {
        KmpFailureKind.OFFLINE,
        KmpFailureKind.TIMEOUT,
        KmpFailureKind.THROTTLED,
        KmpFailureKind.SERVER_ERROR -> true

        KmpFailureKind.UNAUTHENTICATED,
        KmpFailureKind.FORBIDDEN,
        KmpFailureKind.NOT_FOUND,
        KmpFailureKind.INVALID,
        KmpFailureKind.CONFLICT,
        KmpFailureKind.UNKNOWN -> false
    }

/**
 * The sentence a screen shows for this failure.
 *
 * Plain, specific about what happened, and silent about how. Each says what the person can do next where there is
 * anything to do; none names a status code, a host, a type, or a library.
 *
 * @return the user-facing sentence.
 */
public fun KmpFailure.userMessage(): String =
    when (kind) {
        KmpFailureKind.OFFLINE -> "You appear to be offline. Your changes are saved on this device."
        KmpFailureKind.TIMEOUT -> "That took too long. Please try again."
        KmpFailureKind.UNAUTHENTICATED -> "Your session has ended. Please sign in again."
        KmpFailureKind.FORBIDDEN -> "You do not have access to this."
        KmpFailureKind.NOT_FOUND -> "This is no longer available."
        KmpFailureKind.INVALID -> "Some details need correcting."
        KmpFailureKind.CONFLICT -> "Someone else changed this first. Reload to see the latest version."
        KmpFailureKind.THROTTLED -> "Too many requests just now. Please wait a moment and try again."
        KmpFailureKind.SERVER_ERROR -> "Something went wrong on our side. Please try again."
        KmpFailureKind.UNKNOWN -> "Something went wrong. Please try again."
    }

/**
 * The bundle key a translation of this failure's message is looked up under.
 *
 * Derived from the constant name, so a new kind cannot be added without getting a key and the key cannot drift from the
 * constant it names. Deliberately the same key the server-rendered frontend uses for the same failure: an application
 * translating one gets the other for free, and the two cannot disagree about what a rejected save says.
 *
 * Not derived with `name.lowercase()` at each call: on Android R8 rewrites enum names in a release build, so a key
 * built from the name would silently stop matching the bundle in exactly the build that ships.
 */
public fun KmpFailureKind.messageKey(): String =
    when (this) {
        KmpFailureKind.OFFLINE -> "ultima-nexus.failure.offline"
        KmpFailureKind.TIMEOUT -> "ultima-nexus.failure.timeout"
        KmpFailureKind.UNAUTHENTICATED -> "ultima-nexus.failure.unauthenticated"
        KmpFailureKind.FORBIDDEN -> "ultima-nexus.failure.forbidden"
        KmpFailureKind.NOT_FOUND -> "ultima-nexus.failure.not_found"
        KmpFailureKind.INVALID -> "ultima-nexus.failure.invalid"
        KmpFailureKind.CONFLICT -> "ultima-nexus.failure.conflict"
        KmpFailureKind.THROTTLED -> "ultima-nexus.failure.throttled"
        KmpFailureKind.SERVER_ERROR -> "ultima-nexus.failure.server_error"
        KmpFailureKind.UNKNOWN -> "ultima-nexus.failure.unknown"
    }

/**
 * Turns a message key into the sentence a person reads, in their language.
 *
 * The multiplatform peer of the server-rendered frontend's own resolver, and the seam that keeps platform resource
 * loading out of this module: a Compose screen resolves through `Res.string`, a console tool may not translate at all,
 * and neither mechanism belongs in a transport type.
 *
 * Takes a fallback rather than throwing on a missing key, which is what makes [KmpFailure.userMessage] the floor under
 * the whole mechanism: an application that ships no translations shows the built-in sentence rather than a blank space
 * or a key.
 */
public fun interface KmpTextResolver {

    /** The translation for [key], or [fallback] when there is none. */
    public fun resolve(key: String, fallback: String): String

    public companion object {

        /** A resolver that translates nothing and returns every fallback as-is. */
        public val Identity: KmpTextResolver = KmpTextResolver { _, fallback -> fallback }
    }
}

/**
 * The translated sentence for this failure.
 *
 * The overload callers should reach for, because it cannot be called with a key and a fallback that disagree — it takes
 * both from the failure itself.
 */
public fun KmpTextResolver.resolve(failure: KmpFailure): String =
    resolve(failure.kind.messageKey(), failure.userMessage())
