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

import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

/**
 * The account-link decision both stacks apply, held once so it cannot drift
 * between them.
 *
 * <p>
 * An application must not be reachable on one stack and closed on the other
 * for the same person, so the identity read, the refusal and the role mapping
 * live here and the two mappers differ only in how they wait for the linker.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FederatedPrincipalMapper
 * @see    ReactiveFederatedPrincipalMapper
 * @since  0.9.0
 */
final class FederatedAccountLink {

    /** The prefix Spring Security's role checks expect on an authority. */
    private static final String ROLE_PREFIX = "ROLE_";

    /** The error code reported when the application does not know the person. */
    private static final String NOT_LINKED_ERROR = "account_not_linked";

    private FederatedAccountLink() {

        // Not instantiable
    }

    /**
     * The neutral identity the provider asserted for the loaded user.
     *
     * @param  registration The registration the person signed in through.
     * @param  user         The user the provider returned.
     * @return              The identity to hand to the linker.
     */
    static FederatedIdentity identityOf(final ClientRegistration registration, final OAuth2User user) {

        return FederatedIdentityFactory.from(registration.getRegistrationId(),
            FederatedRegistrations.subjectClaimOf(registration), user.getAttributes());
    }

    /**
     * The linked account's principal, or a failed authentication when the
     * linker refused.
     *
     * <p>
     * A refusal becomes a failed authentication rather than an empty-authority
     * success. Those differ in a way that matters: an authenticated principal
     * with no roles passes {@code authenticated()} and is stopped only by a
     * role check, so an application whose rules are per-entity would let an
     * unknown person reach everything not covered by one.
     * </p>
     *
     * @param  account                       What the linker answered.
     * @param  registrationId                The provider the person used.
     * @return                               The linked account's principal.
     * @throws OAuth2AuthenticationException When the linker refused.
     */
    static Principal requireLinked(final @Nullable LinkedAccount account, final String registrationId) {

        if (account == null) {

            throw notLinked(registrationId);
        }

        return account.principal();
    }

    /**
     * The failure reported when the application has no account for the person.
     *
     * @param  registrationId The provider the person used.
     * @return                The authentication failure.
     */
    static OAuth2AuthenticationException notLinked(final String registrationId) {

        return new OAuth2AuthenticationException(new OAuth2Error(NOT_LINKED_ERROR,
            "The '" + registrationId + "' provider authenticated someone this application has no account for.", null));
    }

    /**
     * The principal's roles as Spring Security authorities.
     *
     * @param  principal The linked principal.
     * @return           The granted authorities.
     */
    static Set<GrantedAuthority> authoritiesOf(final Principal principal) {

        final Set<GrantedAuthority> granted = new LinkedHashSet<>();

        for (final String role: principal.roles()) {

            granted.add(new SimpleGrantedAuthority(prefixed(role)));
        }

        return granted;
    }

    /**
     * The authority name for a role, prefixed only when it is not already.
     *
     * <p>
     * A linker may return either form, and prefixing twice would produce
     * {@code ROLE_ROLE_ADMIN}, which matches nothing — a silent authorisation
     * denial rather than an error.
     * </p>
     *
     * @param  role The role as the application named it.
     * @return      The authority name.
     */
    private static String prefixed(final String role) {

        if (role.startsWith(ROLE_PREFIX)) {

            return role;
        }

        return ROLE_PREFIX + role;
    }
}
