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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewerSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendViewerAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendViewerAutoConfigTest {

    /** The signed-in principal's name, which the server stamps as a row's owner. */
    private static final String ALICE = "alice";

    /** The role the signed-in principal holds. */
    private static final Set<String> ROLES = Set.of("USER");

    private static UiViewerSource sourceOver(final StaticListableBeanFactory beans) {

        return new FrontendViewerAutoConfig()
            .ultimaNexusUiViewerSource(beans.getBeanProvider(SecurityContextAccessor.class));
    }

    private static UiViewerSource sourceOver(final @Nullable Principal principal) {

        return sourceOver(new StaticListableBeanFactory(Map.of("accessor", new FixedAccessor(principal))));
    }

    @Test
    void shouldSeeAnonymousViewerWhenNoSecurityIsConfigured() {

        assertThat(sourceOver(new StaticListableBeanFactory()).currentViewer()).isEqualTo(UiViewer.anonymous());
    }

    @Test
    void shouldSeeAnonymousViewerWhenNobodyIsSignedIn() {

        assertThat(sourceOver((Principal) null).currentViewer()).isEqualTo(UiViewer.anonymous());
    }

    // The subject is the principal's name, because that is what the server stamps as a row's owner:
    // comparing with anything else would hide the viewer's own rows from them.
    @Test
    void shouldSeeSignedInPrincipalByTheNameTheServerStampsAsOwner() {

        final UiViewerSource source = sourceOver(new Principal("id-42", ALICE, ROLES, Map.of()));

        assertThat(source.currentViewer()).isEqualTo(UiViewer.signedIn(ALICE, ROLES));
    }

    /**
     * A security-context accessor answering one fixed principal.
     *
     * @param principal the signed-in principal, or {@code null} for an anonymous request.
     */
    private record FixedAccessor(@Nullable Principal principal) implements SecurityContextAccessor {

        @Override
        public Optional<Principal> currentPrincipal() {

            return Optional.ofNullable(principal);
        }

        @Override
        public boolean hasRole(final String role) {

            return currentPrincipal().map(signedIn -> signedIn.hasRole(role)).orElse(false);
        }

        @Override
        public Set<String> currentRoles() {

            return currentPrincipal().map(Principal::roles).orElseGet(Set::of);
        }
    }
}
