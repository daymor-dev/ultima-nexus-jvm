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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit;

import java.nio.charset.StandardCharsets;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitProblemBody;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;

/**
 * Writes what a reactive rate-limit decision puts on the response.
 *
 * <p>
 * Shared by the handler filter and the route filter so a refusal reads the
 * same whichever of the two answered it — and the same as the servlet stack's,
 * since the numbers and the body come from the shared verdict and problem body.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveRateLimitWebFilter
 * @see    ReactiveRouteRateLimitWebFilter
 * @since  0.9.0
 */
final class ReactiveRateLimitResponses {

    private ReactiveRateLimitResponses() {

        // Not instantiable
    }

    /**
     * Writes the IETF observability headers every answer carries.
     *
     * @param response The response.
     * @param verdict  What the bucket decided.
     */
    static void writeHeaders(final ServerHttpResponse response, final RateLimitVerdict verdict) {

        final HttpHeaders headers = response.getHeaders();
        headers.set(RateLimitVerdict.LIMIT_HEADER, Long.toString(verdict.limit()));
        headers.set(RateLimitVerdict.REMAINING_HEADER, Long.toString(verdict.remaining()));
        headers.set(RateLimitVerdict.RESET_HEADER, Long.toString(verdict.resetSeconds()));
    }

    /**
     * Answers {@code 429} with the wait the caller should honour.
     *
     * @param  response The response.
     * @param  verdict  What the bucket decided.
     * @return          The completed response.
     */
    static Mono<Void> refuse(final ServerHttpResponse response, final RateLimitVerdict verdict) {

        final long retryAfter = verdict.retryAfterSeconds();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        final byte[] body = RateLimitProblemBody.of(retryAfter).getBytes(StandardCharsets.UTF_8);
        final DataBuffer buffer = response.bufferFactory().wrap(body);

        return response.writeWith(Mono.just(buffer));
    }
}
