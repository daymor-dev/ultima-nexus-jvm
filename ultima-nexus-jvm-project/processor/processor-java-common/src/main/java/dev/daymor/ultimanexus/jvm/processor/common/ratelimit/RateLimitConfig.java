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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Per-entity rate-limit metadata resolved from the {@code @RateLimit}
 * annotation. Components are vendor-neutral strings — the
 * Spring-specific emitter maps them onto the runtime
 * {@code @RateLimited} marker the framework's rate-limit interceptor
 * reads.
 *
 * <p>
 * Returned by {@link RateLimitResolver#resolve}; consumed by the
 * controller generator to stamp the marker on the generated
 * {@code @RestController}. {@link #disabled()} represents the
 * zero-annotation baseline — no marker is emitted, so the interceptor
 * leaves the controller's endpoints unthrottled.
 * </p>
 *
 * @param  enabled  {@code true} when {@code @RateLimit} was present
 *                  with a non-blank limit on the source entity.
 * @param  limit    the steady-rate expression
 *                  ({@code "<count>/<window>"}).
 * @param  keyBy    the client-identification strategy name.
 * @param  tiers    the per-tier override expressions
 *                  ({@code "<tier>=<count>/<window>"}).
 * @param  burst    the burst allowance above the steady count.
 * @param  onExceed the exceed-action name ({@code REJECT} /
 *                  {@code THROTTLE}).
 * @author          Malcolm Rozé
 * @see             RateLimitResolver
 * @see             dev.daymor.ultimanexus.jvm.annotation.RateLimit
 * @since           0.9.0
 */
public record RateLimitConfig(
    boolean enabled, String limit, String keyBy, List<String> tiers, int burst, String onExceed) {

    /** Default config returned when {@code @RateLimit} is absent or blank. */
    public static final RateLimitConfig DISABLED = new RateLimitConfig(false, "", "USER", List.of(), 0, "REJECT");

    /**
     * Canonical constructor validating and defensively-copying the
     * collection component.
     */
    public RateLimitConfig {

        Objects.requireNonNull(limit, "limit");
        Objects.requireNonNull(keyBy, "keyBy");
        Objects.requireNonNull(tiers, "tiers");
        Objects.requireNonNull(onExceed, "onExceed");
        tiers = Collections.unmodifiableList(new ArrayList<>(tiers));
    }

    /**
     * Returns the singleton baseline config used when no
     * {@code @RateLimit} annotation (or a blank one) is present on
     * the source entity.
     *
     * @return the inert default config.
     */
    public static RateLimitConfig disabled() {

        return DISABLED;
    }
}
