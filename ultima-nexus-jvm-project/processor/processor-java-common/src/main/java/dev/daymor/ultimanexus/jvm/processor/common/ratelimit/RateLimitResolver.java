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

package dev.daymor.ultimanexus.jvm.processor.common.ratelimit;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves {@link RateLimitConfig} from the {@code @RateLimit}
 * annotation on a CRUD-enabled type element.
 *
 * <p>
 * Returns {@link RateLimitConfig#disabled()} when the annotation is
 * absent or carries a blank {@code value} — in both cases the
 * generator emits no rate-limit marker and the controller's endpoints
 * are not throttled. When present with a non-blank limit, every
 * attribute is read verbatim and copied onto the runtime marker.
 * </p>
 *
 * {@snippet :
 * RateLimitConfig config = RateLimitResolver.resolve(typeElement);
 *
 * if (config.enabled()) {
 *
 *     // stamp the @RateLimited marker on the generated controller
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RateLimitConfig
 * @see    dev.daymor.ultimanexus.jvm.annotation.RateLimit
 * @since  0.9.0
 */
public final class RateLimitResolver {

    /** The {@code @RateLimit} annotation FQN. */
    public static final String RATE_LIMIT_FQN = "dev.daymor.ultimanexus.jvm.annotation.RateLimit";

    /** The {@code @RateLimit.value} attribute name. */
    private static final String VALUE_ATTR = "value";

    /** The {@code @RateLimit.keyBy} attribute name. */
    private static final String KEY_BY_ATTR = "keyBy";

    /** The {@code @RateLimit.tier} attribute name. */
    private static final String TIER_ATTR = "tier";

    /** The {@code @RateLimit.burst} attribute name. */
    private static final String BURST_ATTR = "burst";

    /** The {@code @RateLimit.onExceed} attribute name. */
    private static final String ON_EXCEED_ATTR = "onExceed";

    /** {@code @RateLimit.keyBy} default. */
    private static final String DEFAULT_KEY_BY = "USER";

    /** {@code @RateLimit.onExceed} default. */
    private static final String DEFAULT_ON_EXCEED = "REJECT";

    private RateLimitResolver() {

        // Not instantiable
    }

    /**
     * Resolves the rate-limit configuration from a language-neutral
     * declaration.
     *
     * {@snippet :
     *
     * RateLimitConfig config = RateLimitResolver.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved {@link RateLimitConfig} — never
     *                    {@code null}.
     */
    public static RateLimitConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> limited = sourceType.annotation(RATE_LIMIT_FQN);

        if (limited.isEmpty()) {

            return RateLimitConfig.disabled();
        }
        final SourceAnnotation annotation = limited.get();
        final String limit = annotation.stringValue(VALUE_ATTR).orElse("");

        if (limit.isBlank()) {

            return RateLimitConfig.disabled();
        }
        return new RateLimitConfig(true, limit, annotation.stringValue(KEY_BY_ATTR).orElse(DEFAULT_KEY_BY),
            annotation.stringArrayValue(TIER_ATTR), annotation.intValue(BURST_ATTR).orElse(0),
            annotation.stringValue(ON_EXCEED_ATTR).orElse(DEFAULT_ON_EXCEED));
    }
}
