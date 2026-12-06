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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the root a {@link PublicEndpointContribution} resolves its
 * paths against.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PublicEndpointContributionTest {

    /** The API prefix the tests resolve against. */
    private static final String API_PREFIX = "/api";

    /** A route served at the application root. */
    private static final String CALLBACK = "/login/oauth2/code/**";

    /** A contribution written as a lambda keeps the API-prefix default. */
    @Test
    void shouldResolveAgainstTheApiPrefixWhenNoRootIsDeclared() {

        final PublicEndpointContribution contribution = () -> List.of("/auth/sign-in");

        assertThat(contribution.root()).isEqualTo(PublicEndpointRoot.API_PREFIX);
    }

    /** An application-root contribution opens its paths at the root. */
    @Test
    void shouldResolveAgainstTheApplicationRootWhenDeclaredAtRoot() {

        final PublicEndpointContribution contribution = PublicEndpointContribution.atApplicationRoot(List.of(CALLBACK));

        assertThat(contribution.root().prefix(API_PREFIX)).isEmpty();
    }

    /** The application-root contribution keeps its paths exactly as written. */
    @Test
    void shouldKeepPathsVerbatimWhenDeclaredAtRoot() {

        final PublicEndpointContribution contribution = PublicEndpointContribution.atApplicationRoot(List.of(CALLBACK));

        assertThat(contribution.publicPaths()).containsExactly(CALLBACK);
    }

    /** The API-prefix root prepends the prefix it is given. */
    @Test
    void shouldPrependTheApiPrefixWhenRootIsTheApiPrefix() {

        assertThat(PublicEndpointRoot.API_PREFIX.prefix(API_PREFIX)).isEqualTo(API_PREFIX);
    }
}
