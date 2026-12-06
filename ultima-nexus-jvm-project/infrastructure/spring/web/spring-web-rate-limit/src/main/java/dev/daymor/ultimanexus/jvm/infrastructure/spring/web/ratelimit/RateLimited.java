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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Runtime marker carrying a resolved token-bucket rate-limit policy,
 * read at request time by the enforcement point of each web stack — the
 * Spring MVC {@code RateLimitInterceptor} and the WebFlux
 * {@code ReactiveRateLimitWebFilter}.
 *
 * <p>
 * <b>Targets</b>. Legal on both a controller class and an individual
 * handler method:
 * </p>
 * <ul>
 * <li><b>Class</b> — the framework's code generator stamps this on
 * the generated {@code @RestController} of every entity carrying
 * {@code @RateLimit}. Every request handled by that controller is
 * rate limited under the policy.</li>
 * <li><b>Method</b> — hand-written controller methods carry it
 * directly (mapped from a method-level {@code @RateLimit}) to limit
 * one endpoint, overriding any class-level marker for that
 * method.</li>
 * </ul>
 *
 * <p>
 * <b>Resolution order</b>. The interceptor reads the
 * <b>method-level</b> marker first; when none is present it falls
 * back to the <b>class-level</b> marker. A method that carries its
 * own {@code @RateLimited} fully overrides the class-level policy for
 * that one request.
 * </p>
 *
 * <p>
 * The attributes mirror the user-facing {@code @RateLimit}: because
 * that annotation is source-retained, the generator copies its
 * resolved values onto this runtime marker so the interceptor can
 * reconstruct the {@link RateLimitPolicy} (and select a tier
 * override) without reflective access to the source annotation.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RateLimitPolicy
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.METHOD
})
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimited {

    /**
     * The steady-rate limit expression
     * ({@code "<count>/<window>"}).
     *
     * @return the rate expression.
     */
    String value();

    /**
     * The client-identification strategy name (one of {@code USER},
     * {@code API_KEY}, {@code IP}, {@code TENANT}).
     *
     * @return the key strategy name.
     */
    String keyBy() default "USER";

    /**
     * The per-tier override expressions as
     * {@code "<tier>=<count>/<window>"} pairs.
     *
     * @return the tier overrides.
     */
    String[] tier() default {};

    /**
     * The burst allowance above the steady count.
     *
     * @return the burst allowance.
     */
    int burst() default 0;

    /**
     * The exceed-action name: {@code REJECT} refuses an exhausted
     * caller at once, {@code THROTTLE} holds the request until a token
     * refills, within the {@link RateLimitThrottle} cap.
     *
     * @return the exceed-action name.
     */
    String onExceed() default "REJECT";
}
