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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;

/**
 * Resolves the {@code AsyncOperationResponder} method name an async override
 * delegates to, from the entity's {@link AsyncMode}.
 *
 * <p>
 * {@link AsyncMode#POLL} maps to {@code poll} ({@code 202 Accepted} with a
 * {@code Location} pointing at the job-status resource); any other mode maps
 * to {@code fireAndForget} ({@code 202 Accepted} with no {@code Location}).
 * Shared by the single-entity and bulk async weaves so the choice stays
 * consistent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AsyncResponderCall {

    /** The polling responder method. */
    private static final String POLL = "poll";

    /** The fire-and-forget responder method. */
    private static final String FIRE_AND_FORGET = "fireAndForget";

    private AsyncResponderCall() {

        // Not instantiable
    }

    /**
     * Returns the responder method name for the given mode.
     *
     * @param  mode the async dispatch mode.
     * @return      {@code poll} for {@link AsyncMode#POLL}, otherwise
     *              {@code fireAndForget}.
     */
    static String of(final AsyncMode mode) {

        if (mode == AsyncMode.FIRE_AND_FORGET) {

            return FIRE_AND_FORGET;
        }
        return POLL;
    }
}
