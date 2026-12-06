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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit;

import org.springframework.http.HttpStatus;

/**
 * Builds the RFC 9457 problem body a refused request is answered with.
 *
 * <p>
 * Held apart from the writer that sends it because the two web stacks write a
 * body in incompatible ways — a servlet writer, a reactive buffer — while the
 * body itself is identical. A caller must not be able to tell which stack
 * refused it, and the only way to guarantee that is for one place to decide the
 * wording.
 * </p>
 *
 * {@snippet :
 *
 * final String body = RateLimitProblemBody.of(30);
 * // {"type":"about:blank","title":"Too Many Requests","status":429,...,"retryAfter":30}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RateLimitProblemBody {

    /** RFC 9457 {@code type} URI for the rate-limit problem. */
    private static final String PROBLEM_TYPE = "about:blank";

    /** Human-readable problem title. */
    private static final String PROBLEM_TITLE = "Too Many Requests";

    /** Human-readable problem detail. */
    private static final String PROBLEM_DETAIL = "Rate limit exceeded. Retry after the indicated number of seconds.";

    private RateLimitProblemBody() {

        // Not instantiable
    }

    /**
     * The problem body naming how long to wait.
     *
     * @param  retryAfterSeconds How long the caller should wait.
     * @return                   The JSON body.
     */
    public static String of(final long retryAfterSeconds) {

        return "{\"type\":\""
            + PROBLEM_TYPE
            + "\",\"title\":\""
            + PROBLEM_TITLE
            + "\",\"status\":"
            + HttpStatus.TOO_MANY_REQUESTS.value()
            + ",\"detail\":\""
            + PROBLEM_DETAIL
            + "\",\"retryAfter\":"
            + retryAfterSeconds
            + '}';
    }
}
