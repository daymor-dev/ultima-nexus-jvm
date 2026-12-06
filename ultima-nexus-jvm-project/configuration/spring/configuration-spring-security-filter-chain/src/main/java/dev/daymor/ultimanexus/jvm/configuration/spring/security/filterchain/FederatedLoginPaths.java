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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;

/**
 * The routes a federated sign-in flow occupies.
 *
 * <p>
 * Both of them must be reachable without authentication, and for the same
 * reason the sign-in endpoint is: they are how a credential is obtained, so
 * requiring one would close the only door to getting it. They are held here
 * rather than inline because three places need the same two strings — the
 * public-endpoint contribution, the entry point, and the documentation — and a
 * flow whose redirect path disagrees with the client registered at the provider
 * fails with a mismatch the provider reports and the application does not log.
 * </p>
 *
 * {@snippet :
 *
 * // The provider is told to send the person back here:
 * // https://app.example.com/login/oauth2/code/google
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FederatedLoginPaths {

    /**
     * Where a sign-in begins, with the provider named in the last segment —
     * {@code /oauth2/authorization/google}. Spring Security's own default,
     * kept because a provider's registered client refers to the redirect that
     * follows it.
     */
    public static final String AUTHORIZATION_BASE = "/oauth2/authorization";

    /**
     * Where the provider sends the person back, with the provider named in the
     * last segment — {@code /login/oauth2/code/google}. This is the value
     * registered as the redirect URI at the provider.
     */
    public static final String REDIRECT_BASE = "/login/oauth2/code";

    /** Matches every path below a base. */
    private static final String BELOW = "/**";

    /**
     * The number of providers a chooser page would add nothing to: offering one
     * choice is a click that asks nothing, so the person is sent straight on.
     */
    private static final int SINGLE_PROVIDER = 1;

    private FederatedLoginPaths() {

        // Not instantiable
    }

    /**
     * The patterns that must stay reachable unauthenticated.
     *
     * <p>
     * Absolute rather than below the API prefix: the flow is driven by a
     * browser and by the provider's redirect, neither of which knows the
     * prefix the REST controllers are mounted under. Contribute them through
     * {@link #publicEndpoints()}, which keeps them absolute.
     * </p>
     *
     * {@snippet :
     *
     * // ["/oauth2/authorization/**", "/login/oauth2/code/**"]
     * List<String> open = FederatedLoginPaths.publicPatterns();
     * }
     *
     * @return The open patterns, in a fixed order.
     */
    public static List<String> publicPatterns() {

        return List.of(AUTHORIZATION_BASE + BELOW, REDIRECT_BASE + BELOW);
    }

    /**
     * The contribution opening {@link #publicPatterns()} at the application
     * root.
     *
     * <p>
     * Declared at the root rather than below the API prefix because that is
     * where Spring Security serves the two routes: with an API prefix of
     * {@code /api}, a prefix-relative contribution would open
     * {@code /api/oauth2/authorization/**} and leave the real route closed.
     * </p>
     *
     * {@snippet :
     *
     * @Bean
     * PublicEndpointContribution federatedLoginIsPublic() {
     *
     *     return FederatedLoginPaths.publicEndpoints();
     * }
     * }
     *
     * @return The contribution opening the federated routes.
     */
    public static PublicEndpointContribution publicEndpoints() {

        return PublicEndpointContribution.atApplicationRoot(publicPatterns());
    }

    /**
     * Where an unauthenticated browser is sent to sign in.
     *
     * <p>
     * With exactly one provider configured the person is sent straight to it,
     * because a chooser page listing a single choice is a click that asks
     * nothing. With several, Spring Security's generated page lists them.
     * </p>
     *
     * @param  registrationIds The configured registrations.
     * @return                 The path to redirect an unauthenticated browser
     *                         to.
     */
    public static String loginPathFor(final List<String> registrationIds) {

        if (registrationIds.size() == SINGLE_PROVIDER) {

            return AUTHORIZATION_BASE + "/" + registrationIds.getFirst();
        }

        return "/login";
    }
}
