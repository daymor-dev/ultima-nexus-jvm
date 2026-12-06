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
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import io.github.bucket4j.Bucket;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicyResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited;

/**
 * Spring MVC {@link HandlerInterceptor} that enforces the
 * token-bucket rate limit carried by a {@link RateLimited} marker on
 * the resolved handler method or its controller class.
 *
 * <p>
 * <b>Resolution order</b>. The method-level {@link RateLimited} wins;
 * absent one, the class-level marker applies. A request whose handler
 * carries no marker passes through untouched, so the interceptor has
 * zero cost on un-limited endpoints.
 * </p>
 *
 * <p>
 * <b>Per request</b>. The interceptor resolves the bucket key (the
 * controller/method scope combined with the client key from the
 * configured {@link RateLimitKeyResolver}), selects the applicable
 * {@link RateLimitPolicy} (a tier override when the request's tier
 * header matches, else the base limit), and attempts to consume one
 * token from the {@link BucketProvider}'s bucket:
 * </p>
 * <ul>
 * <li><b>Consumed</b> — the request proceeds; the response carries
 * the IETF {@code RateLimit-Limit} / {@code RateLimit-Remaining} /
 * {@code RateLimit-Reset} observability headers so clients can
 * self-pace.</li>
 * <li><b>Throttled</b> — under a {@code THROTTLE} policy an empty
 * bucket holds the request until a token refills, then lets it
 * proceed, provided the refill lies within the
 * {@link RateLimitThrottle} cap.</li>
 * <li><b>Rejected</b> — the request is short-circuited with
 * {@code 429 Too Many Requests}, a {@code Retry-After} header, the
 * same {@code RateLimit-*} headers, and an
 * {@code application/problem+json} (RFC 9457) body.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @see    RateLimited
 * @see    BucketProvider
 * @see    RateLimitKeyResolver
 * @since  0.9.0
 */
public final class RateLimitInterceptor implements HandlerInterceptor {

    /** Default request header carrying the client's pricing/role tier. */
    private static final String TIER_HEADER = "X-RateLimit-Tier";

    /** The bucket backend. */
    private final BucketProvider bucketProvider;

    /** The client-key resolver. */
    private final RateLimitKeyResolver keyResolver;

    /** Renders the RFC 9457 problem body for a 429. */
    private final RateLimitProblemWriter problemWriter;

    /** Caps how long a throttled request waits for its token. */
    private final RateLimitThrottle throttle;

    /**
     * Creates the interceptor wired against the bucket backend, the
     * key resolver, the problem-body writer and the throttle cap.
     *
     * @param bucketProvider the bucket backend.
     * @param keyResolver    the client-key resolver.
     * @param problemWriter  the RFC 9457 problem-body writer.
     * @param throttle       caps how long a throttled request waits.
     */
    public RateLimitInterceptor(
        final BucketProvider bucketProvider, final RateLimitKeyResolver keyResolver,
        final RateLimitProblemWriter problemWriter, final RateLimitThrottle throttle) {

        this.bucketProvider = Objects.requireNonNull(bucketProvider, "bucketProvider");
        this.keyResolver = Objects.requireNonNull(keyResolver, "keyResolver");
        this.problemWriter = Objects.requireNonNull(problemWriter, "problemWriter");
        this.throttle = Objects.requireNonNull(throttle, "throttle");
    }

    @Override
    public boolean preHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler)
        throws IOException {

        if (!(handler instanceof final HandlerMethod handlerMethod)) {

            return true;
        }
        final RateLimited marker = resolveMarker(handlerMethod);
        final RateLimitPolicy policy = resolvePolicy(request, marker);

        if (marker == null || policy == null) {

            return true;
        }
        return enforce(request, response, handlerMethod, marker, policy);
    }

    private static @Nullable
        RateLimitPolicy resolvePolicy(final HttpServletRequest request, final @Nullable RateLimited marker) {

        if (marker == null) {

            return null;
        }
        return RateLimitPolicyResolver.resolve(marker, request.getHeader(TIER_HEADER));
    }

    private boolean enforce(
        final HttpServletRequest request, final HttpServletResponse response, final HandlerMethod handlerMethod,
        final RateLimited marker, final RateLimitPolicy policy)
        throws IOException {

        final String bucketKey = bucketKey(request, handlerMethod, marker);
        final Bucket bucket = bucketProvider.resolveBucket(bucketKey, policy);
        final RateLimitVerdict verdict = throttle.spend(bucket, policy);
        addObservabilityHeaders(response, verdict);

        if (verdict.allowed()) {

            return true;
        }
        rejectTooManyRequests(response, verdict);
        return false;
    }

    private static @Nullable RateLimited resolveMarker(final HandlerMethod handlerMethod) {

        final RateLimited methodLevel = handlerMethod.getMethodAnnotation(RateLimited.class);

        if (methodLevel != null) {

            return methodLevel;
        }
        return handlerMethod.getBeanType().getAnnotation(RateLimited.class);
    }

    private String bucketKey(
        final HttpServletRequest request, final HandlerMethod handlerMethod, final RateLimited marker) {

        final String scope = handlerMethod.getBeanType().getName() + '#' + handlerMethod.getMethod().getName();
        final String clientKey = keyResolver.resolve(request, marker.keyBy());
        return scope + ':' + clientKey;
    }

    private static void addObservabilityHeaders(final HttpServletResponse response, final RateLimitVerdict verdict) {

        response.setHeader(RateLimitVerdict.LIMIT_HEADER, Long.toString(verdict.limit()));
        response.setHeader(RateLimitVerdict.REMAINING_HEADER, Long.toString(verdict.remaining()));
        response.setHeader(RateLimitVerdict.RESET_HEADER, Long.toString(verdict.resetSeconds()));
    }

    private void rejectTooManyRequests(final HttpServletResponse response, final RateLimitVerdict verdict)
        throws IOException {

        final long retryAfter = verdict.retryAfterSeconds();
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        problemWriter.write(response, retryAfter);
        response.flushBuffer();
    }
}
