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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointRoot;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedLoginPaths}, pinning the two routes a provider
 * is configured against and the single-provider shortcut.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedLoginPathsTest {

    /** A configured registration id. */
    private static final String GOOGLE = "google";

    /** The provider-chooser path shown when one provider cannot be singled out. */
    private static final String CHOOSER = "/login";

    /**
     * Both flow routes are open. Closing either would close the only path to
     * obtaining a credential.
     */
    @Test
    void shouldOpenBothFlowRoutesSoSignInCanBeReached() {

        final List<String> patterns = FederatedLoginPaths.publicPatterns();

        assertThat(patterns).containsExactly("/oauth2/authorization/**", "/login/oauth2/code/**");
    }

    /**
     * The flow routes are contributed at the application root, where Spring
     * Security serves them, never below the API prefix.
     */
    @Test
    void shouldContributeFlowRoutesAtApplicationRoot() {

        assertThat(FederatedLoginPaths.publicEndpoints().root()).isEqualTo(PublicEndpointRoot.APPLICATION_ROOT);
    }

    /**
     * The redirect base is Spring Security's own default, because it is the
     * value registered as the redirect URI at the provider — changing it breaks
     * every existing registration.
     */
    @Test
    void shouldKeepRedirectBaseAtTheProviderRegisteredValue() {

        assertThat(List.of(FederatedLoginPaths.REDIRECT_BASE, FederatedLoginPaths.AUTHORIZATION_BASE))
            .containsExactly("/login/oauth2/code", "/oauth2/authorization");
    }

    /** One provider is jumped to directly; a chooser listing one choice asks nothing. */
    @Test
    void shouldGoStraightToTheProviderWhenOnlyOneIsConfigured() {

        assertThat(FederatedLoginPaths.loginPathFor(List.of(GOOGLE))).isEqualTo("/oauth2/authorization/google");
    }

    /** Several providers need the chooser page. */
    @Test
    void shouldShowChooserWhenSeveralProvidersAreConfigured() {

        assertThat(FederatedLoginPaths.loginPathFor(List.of(GOOGLE, "github"))).isEqualTo(CHOOSER);
    }

    /**
     * An unenumerable repository yields the chooser rather than a guess at which
     * provider to jump to.
     */
    @Test
    void shouldShowChooserWhenRegistrationsCannotBeEnumerated() {

        assertThat(FederatedLoginPaths.loginPathFor(List.of())).isEqualTo(CHOOSER);
    }
}
