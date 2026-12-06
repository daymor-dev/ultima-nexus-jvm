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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitProblemBody;

/**
 * Writes the RFC 9457 {@code application/problem+json} body of a
 * {@code 429 Too Many Requests} rate-limit rejection.
 *
 * <p>
 * The body is emitted as a compact JSON literal — the rate-limit
 * module has no serializer dependency, mirroring how the idempotency
 * filter writes its own problem body. The {@code retryAfterSeconds}
 * value is duplicated into the body as a non-standard
 * {@code retryAfter} member so clients that only read the body still
 * see the back-off hint that the {@code Retry-After} header carries.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RateLimitInterceptor
 * @since  0.9.0
 */
public final class RateLimitProblemWriter {

    /**
     * Writes the problem body to the response. The caller is
     * responsible for the status line, {@code Content-Type}, and
     * {@code Retry-After} header; this method writes only the body.
     *
     * @param  response          the response to write to.
     * @param  retryAfterSeconds the back-off hint echoed into the
     *                           body.
     * @throws IOException       when the response writer fails.
     */
    public void write(final HttpServletResponse response, final long retryAfterSeconds) throws IOException {

        response.getWriter().write(RateLimitProblemBody.of(retryAfterSeconds));
    }
}
