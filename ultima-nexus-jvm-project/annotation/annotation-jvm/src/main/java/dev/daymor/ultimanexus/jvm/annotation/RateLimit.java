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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Applies token-bucket rate limiting to the generated controller of
 * a CRUD entity (class-level) or to one custom handler method
 * (method-level).
 *
 * <p>
 * Placed on a {@code @GenerateStack} entity, the limit governs every
 * generated endpoint of that entity's controller. Placed on a
 * hand-written controller method, it governs that one endpoint and
 * overrides any class-level limit for that method. The framework's
 * code generator stamps the resolved policy onto the generated
 * controller as a runtime marker the rate-limit interceptor reads at
 * request time; nothing further is required from the application
 * beyond putting the rate-limit starter on the classpath.
 * </p>
 *
 * <p>
 * Each client (resolved by {@link #keyBy()}) gets its own bucket.
 * When the bucket is empty the request is rejected — or, under
 * {@link #onExceed()} {@code "THROTTLE"}, held until a token refills — with
 * {@code 429 Too Many Requests}, a {@code Retry-After} header, the
 * IETF {@code RateLimit-Limit} / {@code RateLimit-Remaining} /
 * {@code RateLimit-Reset} headers, and an {@code application/problem+json}
 * (RFC 9457) body. The observability headers are also added to
 * successful responses so well-behaved clients can self-pace.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @RateLimit(value = "100/minute", keyBy = "IP", burst = 20)
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.METHOD
})
@Retention(RetentionPolicy.CLASS)
public @interface RateLimit {

    /**
     * The steady-rate limit expressed as
     * {@code "<count>/<window>"}, where {@code <window>} is one of
     * {@code second}, {@code minute}, {@code hour}, or {@code day}
     * (e.g. {@code "100/minute"}). An empty value disables the
     * limit for the annotated target.
     *
     * @return the rate expression
     */
    String value() default "";

    /**
     * The strategy that identifies the client a bucket belongs to.
     *
     * <p>
     * One of {@code "USER"} (the authenticated principal, default),
     * {@code "API_KEY"} (the {@code X-API-Key} request header),
     * {@code "IP"} (the caller's remote address), or {@code "TENANT"}
     * (the resolved tenant identifier). The framework resolves the
     * key through a pluggable resolver SPI, so applications can add
     * their own strategy by registering a bean.
     * </p>
     *
     * @return the key strategy name
     */
    String keyBy() default "USER";

    /**
     * Per-tier overrides of {@link #value()} selected by the
     * client's plan or role at request time, as
     * {@code "<tier>=<count>/<window>"} pairs (e.g.
     * {@code "free=100/minute"}, {@code "pro=10000/minute"}). When
     * the resolved tier matches an entry its limit applies;
     * otherwise {@link #value()} is used.
     *
     * @return the tier overrides
     */
    String[] tier() default {};

    /**
     * Extra tokens, above the steady {@link #value()} capacity, a
     * client may spend in a single burst before the steady refill
     * rate throttles them. {@code 0} (default) means no burst
     * allowance — the bucket capacity equals the steady count.
     *
     * @return the burst allowance (default 0)
     */
    int burst() default 0;

    /**
     * The action taken when a client exhausts its bucket.
     *
     * <p>
     * {@code "REJECT"} (default) responds immediately with
     * {@code 429 Too Many Requests}. {@code "THROTTLE"} holds the
     * request until a token refills and then serves it, as long as the
     * refill lies within the configured maximum wait
     * ({@code ultima-nexus.rate-limit.throttle.max-wait}, five seconds by
     * default); a request that would wait longer is refused with
     * {@code 429} exactly as under {@code "REJECT"}. The servlet stack
     * parks the request thread for the wait, the reactive stack delays
     * the exchange without holding a thread.
     * </p>
     *
     * @return the exceed action name
     */
    String onExceed() default "REJECT";
}
