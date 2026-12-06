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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.Locale;
import java.util.Map;

/**
 * What went wrong, in the only terms a rendered page is allowed to show.
 *
 * <p>
 * A closed set rather than a message, because a message is a string and a
 * string cannot be trusted: the moment a page renders one, every stack trace,
 * SQL fragment, constraint name and internal host on the path to it becomes
 * user-facing. A person reading {@code could not execute statement} learns
 * nothing they can act on, while a stranger reading it may learn the shape of
 * a schema.
 * </p>
 *
 * <p>
 * This is the server-rendered peer of the multiplatform client's own failure
 * vocabulary, and deliberately says the same things: a framework whose two
 * frontends disagreed about what a rejected save looks like would teach its
 * users that the wording means nothing.
 * </p>
 *
 * {@snippet :
 *
 * model.addAttribute("failure", UiFailure.CONFLICT);
 * model.addAttribute("failureMessage", UiFailure.CONFLICT.message());
 * }
 *
 * @author Malcolm Rozé
 * @see    UiAction
 * @since  0.9.0
 */
public enum UiFailure {

    /** The credential is missing, expired, or was rejected. */
    UNAUTHENTICATED("Your session has ended. Please sign in again.", false),

    /** The account is known but is not allowed to do this. */
    FORBIDDEN("You do not have access to this.", false),

    /** What was asked for is not there — deleted, or never existed. */
    NOT_FOUND("This is no longer available.", false),

    /** The submitted values were refused. Field-level detail travels separately. */
    INVALID("Some details need correcting.", false),

    /** Someone else changed the record first. */
    CONFLICT("Someone else changed this first. Reload to see the latest version.", false),

    /** Too many requests in too short a time. */
    THROTTLED("Too many requests just now. Please wait a moment and try again.", true),

    /** The server failed. */
    SERVER_ERROR("Something went wrong on our side. Please try again.", true),

    /** Nothing above fits. Deliberately last, and deliberately vague to a user. */
    UNKNOWN("Something went wrong. Please try again.", true);

    /**
     * The prefix every message key shares.
     * Namespaced so an application's own bundle can hold these keys alongside
     * its own without a collision, and so the set is greppable.
     */
    private static final String KEY_PREFIX = "ultima-nexus.failure.";

    /** HTTP 400. */
    private static final int BAD_REQUEST = 400;

    /** HTTP 401. */
    private static final int UNAUTHORIZED = 401;

    /** HTTP 403. */
    private static final int FORBIDDEN_STATUS = 403;

    /** HTTP 404. */
    private static final int NOT_FOUND_STATUS = 404;

    /** HTTP 409. */
    private static final int CONFLICT_STATUS = 409;

    /** HTTP 410. */
    private static final int GONE = 410;

    /** HTTP 412. */
    private static final int PRECONDITION_FAILED = 412;

    /** HTTP 422. */
    private static final int UNPROCESSABLE = 422;

    /** HTTP 429. */
    private static final int TOO_MANY_REQUESTS = 429;

    /** The status at which a failure stops being the caller's fault. */
    private static final int SERVER_ERROR_FLOOR = 500;

    /**
     * The failure each status the REST layer answers with maps to.
     * A table rather than a switch so adding a status is an entry rather than a
     * branch, and so the mapping reads as the data it is.
     */
    private static final Map<Integer,
        UiFailure> BY_STATUS = Map.of(UNAUTHORIZED, UNAUTHENTICATED, FORBIDDEN_STATUS, FORBIDDEN, NOT_FOUND_STATUS,
            NOT_FOUND, GONE, NOT_FOUND, BAD_REQUEST, INVALID, UNPROCESSABLE, INVALID, CONFLICT_STATUS, CONFLICT,
            PRECONDITION_FAILED, CONFLICT, TOO_MANY_REQUESTS, THROTTLED);

    /** The sentence a page shows for this failure. */
    private final String userMessage;

    /** Whether repeating the same request could plausibly succeed. */
    private final boolean retriable;

    /** The bundle key a translation is looked up under. */
    private final String key;

    UiFailure(final String message, final boolean retryable) {

        this.userMessage = message;
        this.retriable = retryable;
        this.key = KEY_PREFIX + name().toLowerCase(Locale.ROOT);
    }

    /**
     * The sentence a page shows.
     *
     * <p>
     * Plain, specific about what happened, and silent about how. None names a
     * status code, a host, a type, or a library.
     * </p>
     *
     * @return the user-facing message.
     */
    public String message() {

        return userMessage;
    }

    /**
     * The bundle key a translation of {@link #message()} is looked up under.
     *
     * <p>
     * Derived from the constant name, so a new failure cannot be added without
     * getting a key, and the key cannot drift from the constant it names. The
     * sentence from {@link #message()} stays the fallback: an application that
     * ships no translations renders exactly what it rendered before.
     * </p>
     *
     * @return the key, of the form {@code ultima-nexus.failure.conflict}.
     */
    public String messageKey() {

        return key;
    }

    /**
     * Whether repeating the request could plausibly succeed.
     *
     * <p>
     * Drives whether a page offers "Try again": offering it for a rejected
     * credential or a refused value trains people to press a button that cannot
     * help, which is worse than not offering it.
     * </p>
     *
     * @return {@code true} when a retry is worth offering.
     */
    public boolean retryable() {

        return retriable;
    }

    private static UiFailure ofUnmappedStatus(final int status) {

        if (status >= SERVER_ERROR_FLOOR) {

            return SERVER_ERROR;
        }

        return UNKNOWN;
    }

    /**
     * The failure an HTTP status reports.
     *
     * <p>
     * The status is the server's own classification, so it is the most reliable
     * signal available; a body is not, because its shape differs per backend.
     * {@code 422} joins {@code 400} because the framework's own REST layer
     * answers a rejected write with it.
     * </p>
     *
     * @param  status the HTTP status.
     * @return        the failure to render.
     */
    public static UiFailure ofStatus(final int status) {

        final UiFailure mapped = BY_STATUS.get(status);

        if (mapped != null) {

            return mapped;
        }

        return ofUnmappedStatus(status);
    }
}
