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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

/**
 * Reads what a federated sign-in needs from the configured OAuth2 client
 * registrations, identically on both stacks.
 *
 * <p>
 * Two questions recur wherever a provider flow is wired: which claim a
 * registration identifies the person by, and which registrations exist at
 * all. Answering either by hand is easy to get subtly wrong — the subject
 * claim falls back to OIDC's {@code sub} only when the registration names
 * none, and a registration repository is enumerable only in its in-memory
 * form — so the framework answers them once, here, for its own configuration
 * and for any application wiring the flow itself.
 * </p>
 *
 * {@snippet :
 *
 * String subjectClaim = FederatedRegistrations.subjectClaimOf(request.getClientRegistration()); // "id" for GitHub
 *
 * List<String> providers = FederatedRegistrations.registrationIds(registrations); // ["google", "github"]
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedPrincipalMapper
 * @see    ReactiveFederatedPrincipalMapper
 * @since  0.9.0
 */
public final class FederatedRegistrations {

    /** The claim OIDC defines as the provider's identifier for the person. */
    public static final String DEFAULT_SUBJECT_CLAIM = "sub";

    private FederatedRegistrations() {

        // Not instantiable
    }

    /**
     * The claim a registration identifies the person by.
     *
     * <p>
     * The registration's configured {@code user-name-attribute} when it names
     * one, and OIDC's {@code sub} otherwise.
     * </p>
     *
     * {@snippet :
     *
     * // spring.security.oauth2.client.provider.github.user-name-attribute = id
     * String claim = FederatedRegistrations.subjectClaimOf(github); // "id"
     * }
     *
     * @param  registration The client registration.
     * @return              The claim to read the subject from.
     */
    public static String subjectClaimOf(final ClientRegistration registration) {

        final String configured = registration.getProviderDetails().getUserInfoEndpoint().getUserNameAttributeName();

        if (configured == null || configured.isBlank()) {

            return DEFAULT_SUBJECT_CLAIM;
        }

        return configured;
    }

    /**
     * The registration ids a servlet repository holds.
     *
     * <p>
     * {@link ClientRegistrationRepository} is not iterable by contract — only
     * {@code findByRegistrationId} is guaranteed — so this reads the in-memory
     * implementation Spring Boot's property binding produces and answers an
     * empty list for any other.
     * </p>
     *
     * {@snippet :
     *
     * List<String> providers = FederatedRegistrations.registrationIds(clientRegistrationRepository);
     * }
     *
     * @param  registrations The configured registrations.
     * @return               The registration ids in configuration order, empty
     *                       when the repository cannot be enumerated.
     */
    public static List<String> registrationIds(final ClientRegistrationRepository registrations) {

        if (registrations instanceof final InMemoryClientRegistrationRepository inMemory) {

            return idsOf(inMemory);
        }

        return List.of();
    }

    /**
     * The registration ids a reactive repository holds.
     *
     * <p>
     * The reactive peer of
     * {@link #registrationIds(ClientRegistrationRepository)}, with the same
     * rule: only the in-memory implementation is enumerable, and any other
     * answers an empty list.
     * </p>
     *
     * {@snippet :
     *
     * List<String> providers = FederatedRegistrations.reactiveRegistrationIds(reactiveClientRegistrationRepository);
     * }
     *
     * @param  registrations The configured registrations.
     * @return               The registration ids in configuration order, empty
     *                       when the repository cannot be enumerated.
     */
    public static List<String> reactiveRegistrationIds(final ReactiveClientRegistrationRepository registrations) {

        if (registrations instanceof final InMemoryReactiveClientRegistrationRepository inMemory) {

            return idsOf(inMemory);
        }

        return List.of();
    }

    /**
     * The sign-in links a reactive repository's providers are offered under,
     * keyed by the path that starts each sign-in and naming each provider by
     * its client name.
     *
     * <p>
     * What the provider-chooser page lists. Only registrations using the
     * authorization-code grant are offered: they are the ones a person can
     * sign in through. A repository that cannot be enumerated answers no links,
     * as {@link #reactiveRegistrationIds(ReactiveClientRegistrationRepository)}
     * answers no ids.
     * </p>
     *
     * {@snippet :
     *
     * // {"/oauth2/authorization/google" -> "Google"}
     * Map<String, String> links = FederatedRegistrations.reactiveSignInLinks(reactiveClientRegistrationRepository);
     * }
     *
     * @param  registrations The configured registrations.
     * @return               The links in configuration order, empty when the
     *                       repository cannot be enumerated.
     */
    public static Map<String, String> reactiveSignInLinks(final ReactiveClientRegistrationRepository registrations) {

        if (!(registrations instanceof final InMemoryReactiveClientRegistrationRepository inMemory)) {

            return Map.of();
        }
        final Map<String, String> links = new LinkedHashMap<>();

        for (final ClientRegistration registration: inMemory) {

            if (AuthorizationGrantType.AUTHORIZATION_CODE.equals(registration.getAuthorizationGrantType())) {

                links.put(FederatedLoginPaths.AUTHORIZATION_BASE + "/" + registration.getRegistrationId(),
                    registration.getClientName());
            }
        }

        return Collections.unmodifiableMap(links);
    }

    /**
     * Reads the ids out of an enumerable repository.
     *
     * @param  registrations The enumerable registrations.
     * @return               The registration ids.
     */
    private static List<String> idsOf(final Iterable<ClientRegistration> registrations) {

        final List<String> ids = new ArrayList<>();

        for (final ClientRegistration registration: registrations) {

            ids.add(registration.getRegistrationId());
        }

        return Collections.unmodifiableList(ids);
    }
}
