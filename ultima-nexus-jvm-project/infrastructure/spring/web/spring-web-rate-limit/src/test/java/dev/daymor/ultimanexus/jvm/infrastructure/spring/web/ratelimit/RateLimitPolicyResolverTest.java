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

import java.lang.annotation.Annotation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitPolicyResolverTest {

    /** Base limit expression applied when no tier matches. */
    private static final String BASE = "100/minute";

    /** {@code free}-tier override entry. */
    private static final String FREE_TIER = "free=10/minute";

    /** {@code pro}-tier override entry. */
    private static final String PRO_TIER = "pro=10000/minute";

    /** A tier name present in no override entry. */
    private static final String UNMATCHED_TIER = "enterprise";

    /** Expected token count for {@link #BASE}. */
    private static final long BASE_TOKENS = 100L;

    /** Expected token count for the {@code pro} tier. */
    private static final long PRO_TOKENS = 10_000L;

    @Test
    void shouldUseBaseLimitWhenNoTierHeader() {

        final RateLimited marker = marker(BASE, FREE_TIER, PRO_TIER);

        final RateLimitPolicy policy = RateLimitPolicyResolver.resolve(marker, null);

        assertThat(policy).isNotNull();
        assertThat(policy.refillTokens()).isEqualTo(BASE_TOKENS);
    }

    @Test
    void shouldApplyMatchingTierLimitWhenTierHeaderMatches() {

        final RateLimited marker = marker(BASE, FREE_TIER, PRO_TIER);

        final RateLimitPolicy policy = RateLimitPolicyResolver.resolve(marker, "PRO");

        assertThat(policy).isNotNull();
        assertThat(policy.refillTokens()).isEqualTo(PRO_TOKENS);
    }

    @Test
    void shouldFallBackToBaseLimitWhenTierDoesNotMatch() {

        final RateLimited marker = marker(BASE, FREE_TIER);

        final RateLimitPolicy policy = RateLimitPolicyResolver.resolve(marker, UNMATCHED_TIER);

        assertThat(policy).isNotNull();
        assertThat(policy.refillTokens()).isEqualTo(BASE_TOKENS);
    }

    @Test
    void shouldReturnNullWhenBaseExpressionIsBlankAndNoTierMatches() {

        final RateLimited marker = marker("", FREE_TIER);

        assertThat(RateLimitPolicyResolver.resolve(marker, UNMATCHED_TIER)).isNull();
    }

    private static RateLimited marker(final String value, final String... tiers) {

        return new RateLimited() {

            @Override
            public Class<? extends Annotation> annotationType() {

                return RateLimited.class;
            }

            @Override
            public String value() {

                return value;
            }

            @Override
            public String keyBy() {

                return "IP";
            }

            @Override
            public String[] tier() {

                return tiers.clone();
            }

            @Override
            public int burst() {

                return 0;
            }

            @Override
            public String onExceed() {

                return "REJECT";
            }
        };
    }
}
