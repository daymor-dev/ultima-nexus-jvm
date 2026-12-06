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

package dev.daymor.ultimanexus.jvm.processor.common.caching;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CacheControlSpec#resolveBlocking}, the header plan of an entity on the blocking stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheControlSpecBlockingTest {

    /** {@code 30m} == 1800 seconds. */
    private static final long THIRTY_MIN_SECONDS = 1800L;

    private static CachedConfig serviceTier() {

        return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
    }

    // The service tier is never generated for an owned entity, so its header must not hang on that tier: the
    // reply of an owned entity cached with service = OFF still carries a private header.
    @Test
    void shouldScopeHeaderPrivateForOwnedRowsWhoseServiceTierIsOff() {

        final CachedConfig jpaAndHeader
            = new CachedConfig(true, "30m", "", true, false, CacheOperationsConfig.all(), CachedBehaviour.defaults());

        final CacheControlSpec spec = CacheControlSpec.resolveBlocking(jpaAndHeader, true, true);

        assertThat(spec.enabled()).isTrue();
        assertThat(spec.scope()).isEqualTo(CacheControlSpec.SCOPE_PRIVATE);
        assertThat(spec.maxAgeSeconds()).isEqualTo(THIRTY_MIN_SECONDS);
    }

    @Test
    void shouldFollowServiceTierForRowsEveryCallerShares() {

        final CachedConfig jpaOnly
            = new CachedConfig(true, "", "", true, false, CacheOperationsConfig.all(), CachedBehaviour.defaults());

        assertThat(CacheControlSpec.resolveBlocking(jpaOnly, false, false)).isEqualTo(CacheControlSpec.disabled());
        assertThat(CacheControlSpec.resolveBlocking(serviceTier(), false, false).scope())
            .isEqualTo(CacheControlSpec.SCOPE_PUBLIC);
    }

    @Test
    void shouldEmitNoHeaderForOwnedRowsWithoutCached() {

        assertThat(CacheControlSpec.resolveBlocking(CachedConfig.disabled(), true, true))
            .isEqualTo(CacheControlSpec.disabled());
    }
}
