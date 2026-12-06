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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link RedisRegionSpec}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RedisRegionSpecTest {

    /** Sample TTL applied to the spec. */
    private static final Duration TTL = Duration.ofMinutes(30L);

    /** Expected exception message when TTL fails the positivity check. */
    private static final String TTL_MUST_BE_POSITIVE = "ttl must be strictly positive";

    @Test
    void shouldAcceptPositiveTtl() {

        final RedisRegionSpec spec = new RedisRegionSpec(TTL);

        assertThat(spec.ttl()).isEqualTo(TTL);
    }

    @Test
    void shouldAcceptNullTtlMeaningInheritDefault() {

        final RedisRegionSpec spec = new RedisRegionSpec(null);

        assertThat(spec.ttl()).isNull();
    }

    @Test
    void shouldRejectZeroTtl() {

        assertThatIllegalArgumentException().isThrownBy(() -> new RedisRegionSpec(Duration.ZERO))
            .withMessage(TTL_MUST_BE_POSITIVE);
    }

    @Test
    void shouldRejectNegativeTtl() {

        assertThatIllegalArgumentException().isThrownBy(() -> new RedisRegionSpec(Duration.ofMinutes(-1L)))
            .withMessage(TTL_MUST_BE_POSITIVE);
    }
}
