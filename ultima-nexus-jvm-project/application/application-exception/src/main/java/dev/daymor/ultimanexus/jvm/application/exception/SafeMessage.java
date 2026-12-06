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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * What a caller is told when nothing safer is known.
 *
 * <p>
 * The last line of the guarantee that an internal detail never leaves the
 * server. Every classified failure carries its own wording; this is what
 * answers the rest — a null dereference, a driver refusal, a bug nobody
 * anticipated — so that the set of failures with no safe message is empty by
 * construction rather than by diligence.
 * </p>
 *
 * <p>
 * It lives beside the exception hierarchy rather than in a UI module because
 * it is the exception layer's own answer: the REST surface has non-browser
 * callers too, and every one of them is equally entitled not to receive a
 * stack trace.
 * </p>
 *
 * {@snippet :
 *
 * LOGGER.error("Unhandled failure", exception);
 *
 * return ProblemDetail.forStatusAndDetail(INTERNAL_SERVER_ERROR, SafeMessage.UNEXPECTED);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SafeMessage {

    /**
     * What an unclassified failure says.
     *
     * <p>
     * Deliberately vague: a caller can act on "try again", and can act on
     * nothing a more precise message would reveal. The precise version is
     * logged, where the people who can act on it will read it.
     * </p>
     */
    public static final String UNEXPECTED = "Something went wrong. Please try again.";

    /** The title an unclassified failure is reported under. */
    public static final String UNEXPECTED_CODE = "unexpected_error";

    /**
     * What a caller is told when a write collides with a row that already
     * exists.
     *
     * <p>
     * Deliberately names no column, constraint, or value: those describe the
     * schema rather than anything the caller can act on, and echoing the value
     * back tells an unauthenticated caller which ones are already taken.
     * </p>
     */
    public static final String DUPLICATE_KEY = "A record with these values already exists.";

    /** The problem-detail title for a unique-constraint violation. */
    public static final String DUPLICATE_KEY_TITLE = "Conflicting record";

    /**
     * What a caller is told when a write leaves out a value the record
     * cannot be stored without.
     *
     * <p>
     * Names no column for the same reason {@link #DUPLICATE_KEY} names none:
     * the column is schema, not something the caller can act on. A create
     * endpoint validates the fields a client must supply before the write and
     * answers with each missing one named; this is the answer for a write that
     * reached the store without one — through a transport that validates no
     * body, or a field no validation covers.
     * </p>
     */
    public static final String MISSING_VALUE = "A required value is missing.";

    /** The problem-detail title for a not-null-constraint violation. */
    public static final String MISSING_VALUE_TITLE = "Missing required value";

    /**
     * What a caller is told when a write breaks a reference between records.
     *
     * <p>
     * Covers both directions a foreign key refuses: a write pointing at a
     * record that does not exist, and a delete removing a record others still
     * point at. Names neither record nor constraint, for the same reason
     * {@link #DUPLICATE_KEY} names none, and states both causes so the caller
     * knows to check the referenced record or remove its dependents first.
     * </p>
     */
    public static final String BROKEN_REFERENCE
        = "The change refers to a record that does not exist, or removes one that other records still refer to.";

    /** The problem-detail title for a foreign-key-constraint violation. */
    public static final String BROKEN_REFERENCE_TITLE = "Conflicting reference";

    /**
     * What a caller is told when a write carries a value the record's rules
     * do not allow.
     *
     * <p>
     * Names no column and no rule: a check constraint is schema, and quoting
     * its expression would publish it. The caller learns that a value, not
     * the request's shape, is what to correct.
     * </p>
     */
    public static final String DISALLOWED_VALUE = "A value is outside what is allowed.";

    /** The problem-detail title for a check-constraint violation. */
    public static final String DISALLOWED_VALUE_TITLE = "Value not allowed";

    /** What a caller is told when the thing asked for does not exist. */
    public static final String NOT_FOUND = "The requested resource was not found.";

    /** The problem-detail title for a missing resource. */
    public static final String NOT_FOUND_CODE = "not_found";

    /** What a caller is told when the request itself could not be understood. */
    public static final String BAD_REQUEST = "The request could not be understood.";

    /** The problem-detail title for a malformed request. */
    public static final String BAD_REQUEST_CODE = "bad_request";

    /** What a caller is told when credentials are missing or no longer valid. */
    public static final String UNAUTHORIZED = "Authentication is required.";

    /** The problem-detail title for a missing or rejected credential. */
    public static final String UNAUTHORIZED_CODE = "unauthorized";

    /** What an authenticated caller is told when the credential does not permit this. */
    public static final String FORBIDDEN = "You do not have access to this.";

    /** The problem-detail title for an authorised-but-refused request. */
    public static final String FORBIDDEN_CODE = "forbidden";

    /** What a caller is told when the method is not available on this resource. */
    public static final String METHOD_NOT_ALLOWED = "That method is not allowed on this resource.";

    /** The problem-detail title for an unsupported method. */
    public static final String METHOD_NOT_ALLOWED_CODE = "method_not_allowed";

    /** What a caller is told when the body's media type is not accepted. */
    public static final String UNSUPPORTED_MEDIA_TYPE = "That content type is not supported.";

    /** The problem-detail title for a refused media type. */
    public static final String UNSUPPORTED_MEDIA_TYPE_CODE = "unsupported_media_type";

    /** What a caller is told when the request body is larger than accepted. */
    public static final String PAYLOAD_TOO_LARGE = "The request is larger than allowed.";

    /** The problem-detail title for an over-sized body. */
    public static final String PAYLOAD_TOO_LARGE_CODE = "payload_too_large";

    /** What a caller is told when the requested byte range cannot be served. */
    public static final String RANGE_NOT_SATISFIABLE = "The requested range cannot be served.";

    /** The problem-detail title for an unsatisfiable range. */
    public static final String RANGE_NOT_SATISFIABLE_CODE = "range_not_satisfiable";

    /** What a caller is told when a precondition on the request failed. */
    public static final String PRECONDITION_FAILED = "A condition on the request was not met.";

    /** The problem-detail title for a failed precondition. */
    public static final String PRECONDITION_FAILED_CODE = "precondition_failed";

    /** What a caller is told when the request was well-formed but semantically refused. */
    public static final String UNPROCESSABLE = "The request could not be processed.";

    /** The problem-detail title for a semantically refused request. */
    public static final String UNPROCESSABLE_CODE = "unprocessable_entity";

    /** What a caller is told when they have sent too many requests. */
    public static final String TOO_MANY_REQUESTS = "Too many requests — please slow down.";

    /** The problem-detail title for a throttled caller. */
    public static final String TOO_MANY_REQUESTS_CODE = "too_many_requests";

    /**
     * What a caller is told when a service the request depends on failed.
     *
     * <p>
     * The request itself was sound, so the caller is told it may retry rather
     * than correct it. Names neither the service nor its answer: both describe
     * the deployment, not anything the caller can act on, and the downstream
     * error text is exactly the kind of detail that must not leave the server.
     * </p>
     */
    public static final String UPSTREAM_FAILURE
        = "A service this request depends on did not respond as expected. Please try again.";

    /** The problem-detail title for a failed downstream call. */
    public static final String UPSTREAM_FAILURE_CODE = "bad_gateway";

    /** The statuses that carry their own safe wording, keyed by code. */
    private static final Map<Integer, SafeStatusMessage> BY_STATUS
        = Map.ofEntries(Map.entry(400, new SafeStatusMessage(BAD_REQUEST, BAD_REQUEST_CODE)),
            Map.entry(401, new SafeStatusMessage(UNAUTHORIZED, UNAUTHORIZED_CODE)),
            Map.entry(403, new SafeStatusMessage(FORBIDDEN, FORBIDDEN_CODE)),
            Map.entry(404, new SafeStatusMessage(NOT_FOUND, NOT_FOUND_CODE)),
            Map.entry(405, new SafeStatusMessage(METHOD_NOT_ALLOWED, METHOD_NOT_ALLOWED_CODE)),
            Map.entry(409, new SafeStatusMessage(DUPLICATE_KEY, DUPLICATE_KEY_TITLE)),
            Map.entry(412, new SafeStatusMessage(PRECONDITION_FAILED, PRECONDITION_FAILED_CODE)),
            Map.entry(413, new SafeStatusMessage(PAYLOAD_TOO_LARGE, PAYLOAD_TOO_LARGE_CODE)),
            Map.entry(415, new SafeStatusMessage(UNSUPPORTED_MEDIA_TYPE, UNSUPPORTED_MEDIA_TYPE_CODE)),
            Map.entry(416, new SafeStatusMessage(RANGE_NOT_SATISFIABLE, RANGE_NOT_SATISFIABLE_CODE)),
            Map.entry(422, new SafeStatusMessage(UNPROCESSABLE, UNPROCESSABLE_CODE)),
            Map.entry(429, new SafeStatusMessage(TOO_MANY_REQUESTS, TOO_MANY_REQUESTS_CODE)));

    private SafeMessage() {

        // Not instantiable
    }

    /**
     * The safe wording for a status a caller raised, or {@code null} when the
     * status has none of its own.
     *
     * <p>
     * A status a caller can act on deserves to say so. Answering every
     * status with {@link #UNEXPECTED} tells someone who asked for a
     * missing record that the server has no idea what happened, which is
     * both untrue and unactionable — and it is the only diagnostic a typed
     * client has, because the reason phrase is deliberately not copied into
     * the body.
     * </p>
     *
     * <p>
     * {@code 5xx} deliberately returns {@code null}: a server fault has
     * nothing safe to add beyond {@link #UNEXPECTED}, and the detail that
     * would explain it is exactly the detail that must not leave the
     * server.
     * </p>
     *
     * @param  status the HTTP status code being answered with.
     * @return        the caller-safe detail and title for that status, or
     *                {@code null} when the generic body should be used.
     */
    @Nullable
    public static SafeStatusMessage forStatus(final int status) {

        return BY_STATUS.get(status);
    }

    /**
     * The caller-safe {@code detail} and {@code title} pair for one status.
     *
     * @param  detail what the caller is told.
     * @param  title  the problem-detail title, a stable machine-readable
     *                code.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    public record SafeStatusMessage(String detail, String title) {}
}
