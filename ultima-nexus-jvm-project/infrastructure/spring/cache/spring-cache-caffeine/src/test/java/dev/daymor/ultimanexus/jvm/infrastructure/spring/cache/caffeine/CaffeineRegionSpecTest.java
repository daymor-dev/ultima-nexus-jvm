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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link CaffeineRegionSpec}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CaffeineRegionSpecTest {

    /** Sample TTL used across cases. */
    private static final Duration THIRTY_MINUTES = Duration.ofMinutes(30L);

    /** Sample size cap used across cases. */
    private static final Long FIVE_THOUSAND = 5_000L;

    /** {@code maximumSize} component name used in IAE message assertions. */
    private static final String MAXIMUM_SIZE_COMPONENT = "maximumSize";

    @Test
    void shouldAcceptBothTtlAndMaximumSize() {

        final CaffeineRegionSpec spec = new CaffeineRegionSpec(THIRTY_MINUTES, FIVE_THOUSAND);

        assertThat(spec.ttl()).isEqualTo(THIRTY_MINUTES);
        assertThat(spec.maximumSize()).isEqualTo(FIVE_THOUSAND);
    }

    @Test
    void shouldAcceptNullTtlForUnboundedExpiry() {

        final CaffeineRegionSpec spec = new CaffeineRegionSpec(null, FIVE_THOUSAND);

        assertThat(spec.ttl()).isNull();
        assertThat(spec.maximumSize()).isEqualTo(FIVE_THOUSAND);
    }

    @Test
    void shouldAcceptNullMaximumSizeForUnboundedCapacity() {

        final CaffeineRegionSpec spec = new CaffeineRegionSpec(THIRTY_MINUTES, null);

        assertThat(spec.ttl()).isEqualTo(THIRTY_MINUTES);
        assertThat(spec.maximumSize()).isNull();
    }

    @Test
    void shouldAcceptBothNullForFullyUnboundedRegion() {

        final CaffeineRegionSpec spec = new CaffeineRegionSpec(null, null);

        assertThat(spec.ttl()).isNull();
        assertThat(spec.maximumSize()).isNull();
    }

    @Test
    void shouldRejectZeroTtl() {

        assertThatIllegalArgumentException().isThrownBy(() -> new CaffeineRegionSpec(Duration.ZERO, FIVE_THOUSAND))
            .withMessageContaining("ttl");
    }

    @Test
    void shouldRejectNegativeTtl() {

        assertThatIllegalArgumentException()
            .isThrownBy(() -> new CaffeineRegionSpec(Duration.ofSeconds(-1L), FIVE_THOUSAND))
            .withMessageContaining("ttl");
    }

    @Test
    void shouldRejectZeroMaximumSize() {

        assertThatIllegalArgumentException().isThrownBy(() -> new CaffeineRegionSpec(THIRTY_MINUTES, 0L))
            .withMessageContaining(MAXIMUM_SIZE_COMPONENT);
    }

    @Test
    void shouldRejectNegativeMaximumSize() {

        assertThatIllegalArgumentException().isThrownBy(() -> new CaffeineRegionSpec(THIRTY_MINUTES, -1L))
            .withMessageContaining(MAXIMUM_SIZE_COMPONENT);
    }
}
