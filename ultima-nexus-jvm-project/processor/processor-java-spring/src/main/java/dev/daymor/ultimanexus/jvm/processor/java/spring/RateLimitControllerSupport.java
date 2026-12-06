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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;

/**
 * Codegen helper that stamps the runtime
 * {@code @dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited}
 * marker on the generated {@code @RestController} from the resolved
 * {@link RateLimitConfig}.
 *
 * <p>
 * The marker is class-level: the whole controller shares one policy,
 * matching the {@code @RateLimit} annotation's {@code TYPE} scope on
 * the source entity. The framework's rate-limit enforcement — the
 * Spring MVC interceptor or the WebFlux web filter — reads the
 * marker at request time, resolves the per-client bucket, and rejects
 * exhausted clients with {@code 429 Too Many Requests}. Only emitted
 * when the entity carries a non-blank {@code @RateLimit}; otherwise
 * the controller is left unmarked and its endpoints are not
 * throttled.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RateLimitConfig
 * @since  0.9.0
 */
public final class RateLimitControllerSupport {

    /** {@code @RateLimited.value} member name. */
    private static final String VALUE = "value";

    /** {@code @RateLimited.keyBy} member name. */
    private static final String KEY_BY = "keyBy";

    /** {@code @RateLimited.tier} member name. */
    private static final String TIER = "tier";

    /** {@code @RateLimited.burst} member name. */
    private static final String BURST = "burst";

    /** {@code @RateLimited.onExceed} member name. */
    private static final String ON_EXCEED = "onExceed";

    /** Default {@code keyBy} value the marker omits. */
    private static final String DEFAULT_KEY_BY = "USER";

    /** Default {@code onExceed} value the marker omits. */
    private static final String DEFAULT_ON_EXCEED = "REJECT";

    private RateLimitControllerSupport() {

        // Not instantiable
    }

    /**
     * Adds the {@code @RateLimited} marker to the controller builder
     * when the resolved {@link RateLimitConfig} is enabled. No-op
     * otherwise (including when {@code @RateLimit} is absent).
     *
     * @param builder the controller builder.
     * @param config  the resolved per-entity rate-limit config.
     */
    public static void addRateLimitIfNeeded(final TypeSpec.Builder builder, final RateLimitConfig config) {

        if (!config.enabled()) {

            return;
        }
        builder.addAnnotation(build(config));
    }

    private static AnnotationSpec build(final RateLimitConfig config) {

        final AnnotationSpec.Builder marker
            = AnnotationSpec.builder(SpringClassNames.RATE_LIMITED).addMember(VALUE, "$S", config.limit());

        if (!DEFAULT_KEY_BY.equals(config.keyBy())) {

            marker.addMember(KEY_BY, "$S", config.keyBy());
        }

        for (final String tier: config.tiers()) {

            marker.addMember(TIER, "$S", tier);
        }

        if (config.burst() != 0) {

            marker.addMember(BURST, "$L", config.burst());
        }

        if (!DEFAULT_ON_EXCEED.equals(config.onExceed())) {

            marker.addMember(ON_EXCEED, "$S", config.onExceed());
        }
        return marker.build();
    }
}
