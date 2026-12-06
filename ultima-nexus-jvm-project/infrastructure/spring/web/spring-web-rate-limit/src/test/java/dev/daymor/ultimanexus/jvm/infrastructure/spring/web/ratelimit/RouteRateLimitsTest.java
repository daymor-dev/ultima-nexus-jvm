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

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link RouteRateLimits}: which route a path falls under, and the
 * bucket a client counts against there.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RouteRateLimitsTest {

    /** A narrow route, declared first. */
    private static final String SIGN_IN = "sign-in";

    /** The sign-in route one limit names exactly. */
    private static final String SIGN_IN_PATH = "/api/auth/sign-in";

    /** A broad route, declared second. */
    private static final String AUTH = "auth";

    /** Prefix the client address is built from, in the RFC 5737 documentation range. */
    private static final String CLIENT_PREFIX = "198.51.100.";

    /** A client address. */
    private static final String CLIENT = CLIENT_PREFIX + 7;

    /** Five requests a minute. */
    private static final RateLimitPolicy POLICY
        = new RateLimitPolicy(5L, 5L, RateLimitWindow.MINUTE, RateLimitPolicy.ExceedAction.REJECT);

    /** The narrow route ahead of the broad one. */
    private final RouteRateLimits limits
        = new RouteRateLimits(List.of(new RouteRateLimit(SIGN_IN, List.of(SIGN_IN_PATH), POLICY),
            new RouteRateLimit(AUTH, List.of("/api/auth/**", "/oauth2/broker/**"), POLICY)));

    @Test
    void shouldApplyFirstMatchingRouteWhenSeveralMatch() {

        // Act and Assert
        assertThat(limits.limitFor(SIGN_IN_PATH)).map(RouteRateLimit::name).contains(SIGN_IN);
    }

    @Test
    void shouldMatchAnyOfRoutePatterns() {

        // Act and Assert
        assertThat(limits.limitFor("/oauth2/broker/token")).map(RouteRateLimit::name).contains(AUTH);
    }

    @Test
    void shouldApplyNothingWhenNoRouteMatches() {

        // Act and Assert
        assertThat(limits.limitFor("/api/tracks")).isEmpty();
    }

    @Test
    void shouldKeyBucketByRouteAndClient() {

        // Arrange
        final RouteRateLimit route = limits.routes().getFirst();

        // Act
        final String key = RouteRateLimits.bucketKey(route, CLIENT);

        // Assert
        assertThat(key).isEqualTo("route:" + SIGN_IN + ':' + CLIENT);
    }

    @Test
    void shouldRefuseTwoRoutesUnderOneName() {

        // Arrange
        final List<RouteRateLimit> twins = List.of(new RouteRateLimit(AUTH, List.of("/a/**"), POLICY),
            new RouteRateLimit(AUTH, List.of("/b/**"), POLICY));

        // Act and Assert
        assertThatThrownBy(() -> new RouteRateLimits(twins)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(AUTH);
    }
}
