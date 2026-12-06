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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.net.HttpURLConnection;
import java.util.Map;

/**
 * The transport-neutral family of an HTTP error status, so each transport can name its nearest equivalent without
 * repeating the table of status numbers.
 *
 * {@snippet :
 *
 * ErrorKind kind = ErrorKind.ofStatus(422);
 * }
 *
 * @author Malcolm Rozé
 * @see    MappedError
 * @since  0.9.0
 */
public enum ErrorKind {

    /** The request is malformed or not acceptable: any other 4xx status. */
    INVALID,

    /** The caller is not authenticated: 401. */
    UNAUTHENTICATED,

    /** The caller may not do this: 403. */
    FORBIDDEN,

    /** The thing does not exist: 404. */
    NOT_FOUND,

    /** The state of the thing refuses the request: 409, 412 and 422. */
    CONFLICT,

    /** The caller sent too many requests: 429. */
    RATE_LIMITED,

    /** The operation took too long: 408 and 504. */
    TIMEOUT,

    /** The operation is not available: 501. */
    NOT_IMPLEMENTED,

    /** The service or a service it depends on is not available now: 502 and 503. */
    UNAVAILABLE,

    /** Any other server failure: the remaining 5xx statuses. */
    INTERNAL;

    /** HTTP 422 -- no constant in {@link HttpURLConnection}. */
    private static final int UNPROCESSABLE = 422;

    /** HTTP 429 -- no constant in {@link HttpURLConnection}. */
    private static final int TOO_MANY_REQUESTS = 429;

    /**
     * The family of each status that has one of its own; every other status is {@link #INVALID} or {@link #INTERNAL}.
     */
    private static final Map<Integer, ErrorKind> BY_STATUS = buildIndex();

    /**
     * Classifies an HTTP error status.
     *
     * {@snippet :
     *
     * ErrorKind kind = ErrorKind.ofStatus(404);
     * }
     *
     * @param  status the HTTP status.
     * @return        its family.
     */
    public static ErrorKind ofStatus(final int status) {

        final ErrorKind known = BY_STATUS.get(status);

        if (known != null) {

            return known;
        }

        if (status < HttpURLConnection.HTTP_INTERNAL_ERROR) {

            return INVALID;
        }
        return INTERNAL;
    }

    private static Map<Integer, ErrorKind> buildIndex() {

        return Map.ofEntries(Map.entry(HttpURLConnection.HTTP_UNAUTHORIZED, UNAUTHENTICATED),
            Map.entry(HttpURLConnection.HTTP_FORBIDDEN, FORBIDDEN),
            Map.entry(HttpURLConnection.HTTP_NOT_FOUND, NOT_FOUND),
            Map.entry(HttpURLConnection.HTTP_CLIENT_TIMEOUT, TIMEOUT),
            Map.entry(HttpURLConnection.HTTP_CONFLICT, CONFLICT),
            Map.entry(HttpURLConnection.HTTP_PRECON_FAILED, CONFLICT), Map.entry(UNPROCESSABLE, CONFLICT),
            Map.entry(TOO_MANY_REQUESTS, RATE_LIMITED),
            Map.entry(HttpURLConnection.HTTP_NOT_IMPLEMENTED, NOT_IMPLEMENTED),
            Map.entry(HttpURLConnection.HTTP_BAD_GATEWAY, UNAVAILABLE),
            Map.entry(HttpURLConnection.HTTP_UNAVAILABLE, UNAVAILABLE),
            Map.entry(HttpURLConnection.HTTP_GATEWAY_TIMEOUT, TIMEOUT));
    }
}
