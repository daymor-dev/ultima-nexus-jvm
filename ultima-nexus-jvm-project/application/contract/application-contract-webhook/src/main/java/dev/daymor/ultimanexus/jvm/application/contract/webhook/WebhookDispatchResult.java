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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import org.jspecify.annotations.Nullable;

/**
 * What a subscriber's endpoint answered to one delivery attempt.
 *
 * <p>
 * Acceptance is any 2xx, matching what consumers universally implement and
 * what the retry decision needs to know. A status is absent when the
 * endpoint could not be reached at all, which is why it is nullable rather
 * than defaulted to a synthetic code that would be indistinguishable from a
 * real one the endpoint returned.
 * </p>
 *
 * {@snippet :
 *
 * WebhookDispatchResult accepted = WebhookDispatchResult.accepted(200);
 *
 * WebhookDispatchResult refused = WebhookDispatchResult.rejected(503, "service unavailable");
 *
 * WebhookDispatchResult unreachable = WebhookDispatchResult.unreachable("connection timed out");
 * }
 *
 * @param  statusCode the HTTP status received, or {@code null} when the
 *                    endpoint was unreachable.
 * @param  accepted   whether the endpoint accepted the delivery.
 * @param  detail     the failure detail, or {@code null} on acceptance.
 * @author            Malcolm Rozé
 * @see               WebhookDispatchPort
 * @since             0.9.0
 */
public record WebhookDispatchResult(@Nullable Integer statusCode, boolean accepted, @Nullable String detail) {

    /** The lowest status counting as acceptance. */
    private static final int LOWEST_SUCCESS = 200;

    /** The first status above the accepted range. */
    private static final int ABOVE_SUCCESS = 300;

    /**
     * Creates an accepted result.
     *
     * @param  statusCode the accepting status.
     * @return            the result.
     */
    public static WebhookDispatchResult accepted(final int statusCode) {

        return new WebhookDispatchResult(statusCode, true, null);
    }

    /**
     * Creates a result for an endpoint that answered but refused.
     *
     * @param  statusCode the refusing status.
     * @param  detail     what went wrong.
     * @return            the result.
     */
    public static WebhookDispatchResult rejected(final int statusCode, final String detail) {

        return new WebhookDispatchResult(statusCode, false, detail);
    }

    /**
     * Creates a result for an endpoint that could not be reached.
     *
     * @param  detail what went wrong.
     * @return        the result.
     */
    public static WebhookDispatchResult unreachable(final String detail) {

        return new WebhookDispatchResult(null, false, detail);
    }

    /**
     * Creates a result from a received status.
     *
     * @param  statusCode the status received.
     * @param  detail     the detail to record when the status is refusing.
     * @return            the result.
     */
    public static WebhookDispatchResult of(final int statusCode, final String detail) {

        if (statusCode >= LOWEST_SUCCESS && statusCode < ABOVE_SUCCESS) {

            return accepted(statusCode);
        }
        return rejected(statusCode, detail);
    }
}
