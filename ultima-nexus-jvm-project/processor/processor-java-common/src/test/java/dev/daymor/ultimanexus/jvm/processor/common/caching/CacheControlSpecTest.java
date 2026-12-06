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

import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CacheControlSpec}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheControlSpecTest {

    /** {@code 30m} == 1800 seconds. */
    private static final long THIRTY_MIN_SECONDS = 1800L;

    /** {@code 2h} == 7200 seconds. */
    private static final long TWO_HOUR_SECONDS = 7200L;

    /** {@code 45s} == 45 seconds. */
    private static final long FORTY_FIVE_SECONDS = 45L;

    /** {@code "120"} bare-digits == 120 seconds. */
    private static final long ONE_TWENTY_SECONDS = 120L;

    /** {@code PT2H30M} == 9000 seconds. */
    private static final long PT_2H_30M_SECONDS = 9000L;

    private static CachedConfig cached(final String ttl, final HttpCachePolicy policy) {

        final CachedBehaviour behaviour = new CachedBehaviour(true, true, policy);
        return new CachedConfig(true, ttl, "", true, true, CacheOperationsConfig.all(), behaviour);
    }

    @Test
    void shouldReturnDisabledWhenCachedConfigDoesNotEmitServiceAnnotations() {

        assertThat(CacheControlSpec.resolve(CachedConfig.disabled(), false)).isEqualTo(CacheControlSpec.disabled());
    }

    @Test
    void shouldDeriveAutoPublicWhenSecurityAbsent() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("", HttpCachePolicy.AUTO), false);

        assertThat(spec.enabled()).isTrue();
        assertThat(spec.scope()).isEqualTo(CacheControlSpec.SCOPE_PUBLIC);
        assertThat(spec.suppressCaching()).isFalse();
        assertThat(spec.maxAgeSeconds()).isEqualTo(CacheControlSpec.DEFAULT_TTL_SECONDS);
    }

    @Test
    void shouldDeriveAutoPrivateWhenSecurityPresent() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("", HttpCachePolicy.AUTO), true);

        assertThat(spec.scope()).isEqualTo(CacheControlSpec.SCOPE_PRIVATE);
        assertThat(spec.scopeConstantName()).isEqualTo("PRIVATE");
    }

    @Test
    void shouldExposeUppercaseScopeConstantNameForPublicScope() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("", HttpCachePolicy.PUBLIC), true);

        assertThat(spec.scopeConstantName()).isEqualTo("PUBLIC");
    }

    @Test
    void shouldHonourExplicitPublicPolicyEvenWithSecurity() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("", HttpCachePolicy.PUBLIC), true);

        assertThat(spec.scope()).isEqualTo(CacheControlSpec.SCOPE_PUBLIC);
    }

    @Test
    void shouldHonourExplicitPrivatePolicyEvenWithoutSecurity() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("", HttpCachePolicy.PRIVATE), false);

        assertThat(spec.scope()).isEqualTo(CacheControlSpec.SCOPE_PRIVATE);
    }

    @Test
    void shouldMarkSuppressCachingWhenPolicyIsNoStore() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("", HttpCachePolicy.NO_STORE), false);

        assertThat(spec.suppressCaching()).isTrue();
    }

    @Test
    void shouldParseSpringMinuteTtl() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("30m", HttpCachePolicy.PUBLIC), false);

        assertThat(spec.maxAgeSeconds()).isEqualTo(THIRTY_MIN_SECONDS);
    }

    @Test
    void shouldParseSpringHourTtl() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("2h", HttpCachePolicy.PUBLIC), false);

        assertThat(spec.maxAgeSeconds()).isEqualTo(TWO_HOUR_SECONDS);
    }

    @Test
    void shouldParseSpringSecondTtl() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("45s", HttpCachePolicy.PUBLIC), false);

        assertThat(spec.maxAgeSeconds()).isEqualTo(FORTY_FIVE_SECONDS);
    }

    @Test
    void shouldParseBareDigitsAsSeconds() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("120", HttpCachePolicy.PUBLIC), false);

        assertThat(spec.maxAgeSeconds()).isEqualTo(ONE_TWENTY_SECONDS);
    }

    @Test
    void shouldParseIso8601Duration() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("PT2H30M", HttpCachePolicy.PUBLIC), false);

        assertThat(spec.maxAgeSeconds()).isEqualTo(PT_2H_30M_SECONDS);
    }

    @Test
    void shouldFallbackToDefaultOnUnparseableTtl() {

        final CacheControlSpec spec = CacheControlSpec.resolve(cached("not-a-duration", HttpCachePolicy.PUBLIC), false);

        assertThat(spec.maxAgeSeconds()).isEqualTo(CacheControlSpec.DEFAULT_TTL_SECONDS);
    }

    @Test
    void shouldEmitHeaderOnlyPlanWhenTheServiceTierIsOff() {

        final CachedBehaviour behaviour = new CachedBehaviour(true, true, HttpCachePolicy.AUTO);
        final CachedConfig headerOnly
            = new CachedConfig(true, "30m", "", false, false, CacheOperationsConfig.none(), behaviour);

        assertThat(CacheControlSpec.resolve(headerOnly, false)).as("the blocking plan needs the service tier")
            .isEqualTo(CacheControlSpec.disabled());
        final CacheControlSpec spec = CacheControlSpec.resolveHeaderOnly(headerOnly, false);

        assertThat(spec.enabled()).isTrue();
        assertThat(spec.scope()).isEqualTo(CacheControlSpec.SCOPE_PUBLIC);
        assertThat(spec.maxAgeSeconds()).isEqualTo(THIRTY_MIN_SECONDS);
    }

    @Test
    void shouldDeriveHeaderOnlyPrivateWhenRowsBelongToOneCaller() {

        final CachedBehaviour behaviour = new CachedBehaviour(true, true, HttpCachePolicy.AUTO);
        final CachedConfig headerOnly
            = new CachedConfig(true, "", "", false, false, CacheOperationsConfig.none(), behaviour);

        assertThat(CacheControlSpec.resolveHeaderOnly(headerOnly, true).scope())
            .isEqualTo(CacheControlSpec.SCOPE_PRIVATE);
    }

    @Test
    void shouldBeDisabledForHeaderOnlyWhenTheEntityIsNotCached() {

        assertThat(CacheControlSpec.resolveHeaderOnly(CachedConfig.disabled(), true))
            .isEqualTo(CacheControlSpec.disabled());
    }

    @Test
    void shouldSayWhenPublicPolicyWouldShareCallerRows() {

        assertThat(CacheControlSpec.sharesRequestScopedRows(cached("", HttpCachePolicy.PUBLIC), true)).isTrue();
        assertThat(CacheControlSpec.sharesRequestScopedRows(cached("", HttpCachePolicy.PUBLIC), false)).isFalse();
        assertThat(CacheControlSpec.sharesRequestScopedRows(cached("", HttpCachePolicy.AUTO), true)).isFalse();
        assertThat(CacheControlSpec.sharesRequestScopedRows(cached("", HttpCachePolicy.PRIVATE), true)).isFalse();
        assertThat(CacheControlSpec.sharesRequestScopedRows(cached("", HttpCachePolicy.NO_STORE), true)).isFalse();
        assertThat(CacheControlSpec.sharesRequestScopedRows(CachedConfig.disabled(), true)).isFalse();
    }
}
