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

import java.util.List;

import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RateLimitControllerSupport}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RateLimitControllerSupportTest {

    /** Runtime marker FQN. */
    private static final String RATE_LIMITED_FQN
        = "@dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited";

    /** Runtime marker short name. */
    private static final String RATE_LIMITED_SHORT = "RateLimited";

    /** Steady limit used in the emission tests. */
    private static final String LIMIT = "100/minute";

    /** Free-tier override fixture. */
    private static final String FREE_TIER = "free=10/minute";

    /** Pro-tier override fixture. */
    private static final String PRO_TIER = "pro=10000/minute";

    /** Burst allowance fixture. */
    private static final int BURST = 20;

    @Test
    void shouldEmitNothingWhenRateLimitDisabled() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("X");
        RateLimitControllerSupport.addRateLimitIfNeeded(builder, RateLimitConfig.disabled());

        assertThat(builder.build().toString()).doesNotContain(RATE_LIMITED_SHORT);
    }

    @Test
    void shouldEmitOnlyLimitWhenDefaultsElsewhere() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("X");
        RateLimitControllerSupport.addRateLimitIfNeeded(builder,
            new RateLimitConfig(true, LIMIT, "USER", List.of(), 0, "REJECT"));

        final String emitted = builder.build().toString();
        assertThat(emitted).contains(RATE_LIMITED_FQN)
            .contains('"' + LIMIT + '"')
            .doesNotContain("keyBy")
            .doesNotContain("burst")
            .doesNotContain("onExceed")
            .doesNotContain("tier");
    }

    @Test
    void shouldEmitNonDefaultAttributesWhenSet() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("X");
        RateLimitControllerSupport.addRateLimitIfNeeded(builder,
            new RateLimitConfig(true, LIMIT, "IP", List.of(FREE_TIER, PRO_TIER), BURST, "THROTTLE"));

        final String emitted = builder.build().toString();
        assertThat(emitted).contains(RATE_LIMITED_FQN)
            .contains("keyBy = \"IP\"")
            .contains("burst = " + BURST)
            .contains("onExceed = \"THROTTLE\"")
            .contains(FREE_TIER)
            .contains(PRO_TIER);
    }
}
