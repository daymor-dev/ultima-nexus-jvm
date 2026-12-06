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
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

/**
 * Unit tests for {@link FederatedRegistrations}, the one place both stacks
 * read the subject claim and the configured providers from.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedRegistrationsTest {

    /** A registration naming its subject claim uses that claim. */
    @Test
    void shouldReadConfiguredClaimWhenRegistrationNamesOne() {

        final String claim = FederatedRegistrations.subjectClaimOf(FederatedLoginFixtures.gitHubRegistration());

        assertThat(claim).isEqualTo(FederatedLoginFixtures.GITHUB_SUBJECT_CLAIM);
    }

    /** A registration naming none falls back to OIDC's {@code sub}. */
    @Test
    void shouldFallBackToOidcSubjectWhenRegistrationNamesNoClaim() {

        final String claim = FederatedRegistrations.subjectClaimOf(FederatedLoginFixtures.googleRegistration());

        assertThat(claim).isEqualTo(FederatedRegistrations.DEFAULT_SUBJECT_CLAIM);
    }

    /** A servlet in-memory repository is enumerated in configuration order. */
    @Test
    void shouldListRegistrationIdsWhenServletRepositoryIsInMemory() {

        final ClientRegistrationRepository registrations = new InMemoryClientRegistrationRepository(
            FederatedLoginFixtures.gitHubRegistration(), FederatedLoginFixtures.googleRegistration());

        assertThat(FederatedRegistrations.registrationIds(registrations)).containsExactly(FederatedLoginFixtures.GITHUB,
            FederatedLoginFixtures.GOOGLE);
    }

    /** A reactive in-memory repository is enumerated the same way. */
    @Test
    void shouldListRegistrationIdsWhenReactiveRepositoryIsInMemory() {

        final InMemoryReactiveClientRegistrationRepository registrations
            = new InMemoryReactiveClientRegistrationRepository(FederatedLoginFixtures.googleRegistration());

        assertThat(FederatedRegistrations.reactiveRegistrationIds(registrations))
            .isEqualTo(List.of(FederatedLoginFixtures.GOOGLE));
    }

    /** Each reactive provider is offered under the path that starts its sign-in, by its client name. */
    @Test
    void shouldOfferEachProviderWhenReactiveRepositoryIsInMemory() {

        final InMemoryReactiveClientRegistrationRepository registrations
            = new InMemoryReactiveClientRegistrationRepository(FederatedLoginFixtures.gitHubRegistration(),
                FederatedLoginFixtures.googleRegistration());

        assertThat(FederatedRegistrations.reactiveSignInLinks(registrations)).containsExactly(
            entry(signInPath(FederatedLoginFixtures.GITHUB), FederatedLoginFixtures.GITHUB),
            entry(signInPath(FederatedLoginFixtures.GOOGLE), FederatedLoginFixtures.GOOGLE));
    }

    /** A reactive repository that cannot be enumerated offers no provider rather than a guess. */
    @Test
    void shouldOfferNothingWhenReactiveRepositoryCannotBeEnumerated() {

        final ReactiveClientRegistrationRepository lookupOnly = registrationId -> Mono.empty();

        assertThat(FederatedRegistrations.reactiveSignInLinks(lookupOnly)).isEmpty();
    }

    /** A repository that cannot be enumerated answers no ids rather than a guess. */
    @Test
    void shouldListNothingWhenRepositoryCannotBeEnumerated() {

        final ClientRegistrationRepository lookupOnly = registrationId -> null;

        assertThat(FederatedRegistrations.registrationIds(lookupOnly)).isEmpty();
    }

    /**
     * The path a provider's sign-in starts at.
     *
     * @param  registrationId The provider.
     * @return                The path.
     */
    private static String signInPath(final String registrationId) {

        return FederatedLoginPaths.AUTHORIZATION_BASE + "/" + registrationId;
    }
}
