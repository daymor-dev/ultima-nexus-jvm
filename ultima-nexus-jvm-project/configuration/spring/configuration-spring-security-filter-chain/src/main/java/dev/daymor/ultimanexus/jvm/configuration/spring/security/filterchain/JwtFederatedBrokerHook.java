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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCookie;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

/**
 * The broker hook the framework supplies when the application signs its own
 * tokens: a short-lived bearer token naming the linked account.
 *
 * <p>
 * Signed with the chain's own key, so the resource server that validates
 * every other bearer token validates this one too, and the account's roles
 * travel in the claim the chain reads roles from. The subject is the
 * account's id — never the provider's subject — so row ownership and auditing
 * record the application's account. The audience is the client that redeemed
 * the code.
 * </p>
 *
 * <p>
 * No refresh token is issued: when the token expires the client signs in
 * again, which through a provider it already trusts is one tap. An
 * application wanting long-lived sessions supplies its own
 * {@link FederatedBrokerHook}.
 * </p>
 *
 * <p>
 * When the chain accepts a bearer-token cookie
 * ({@code ultima-nexus.security.filter-chain.jwt.bearer-token-cookie}), a
 * {@link FederatedBrokerProperties.ClientKind#BROWSER browser} client also
 * receives the token in that cookie — {@code HttpOnly}, {@code Secure},
 * {@code SameSite=Strict}, living as long as the token — so its media
 * elements and downloads are authenticated from the first request. A native
 * client has no cookie jar to receive it, so none is set for one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JwtFederatedBrokerHook implements FederatedBrokerHook {

    /** The claim carrying the account's display name. */
    private static final String NAME_CLAIM = "name";

    /** The prefix Spring Security's role authorities carry, which the roles claim does not. */
    private static final String ROLE_PREFIX = "ROLE_";

    /** Signs the token. */
    private final JwtEncoder encoder;

    /** The claim the chain reads roles from. */
    private final String rolesClaim;

    /** How long the token is valid. */
    private final Duration lifetime;

    /** The clock the token's timestamps are read from. */
    private final Clock clock;

    /** The cookie the chain reads a bearer token from, or {@code null} when it reads none. */
    private final @Nullable String bearerTokenCookie;

    /** The clients that are browser-based apps, which alone receive the cookie. */
    private final Set<String> browserClients;

    /**
     * Creates the hook.
     *
     * @param encoder    Signs the token with the chain's key.
     * @param rolesClaim The claim the chain reads roles from.
     * @param lifetime   How long the token is valid.
     * @param clock      The clock the timestamps are read from.
     * @param cookie     The cookie the chain reads a bearer token from, or
     *                   {@code null} when it reads none.
     * @param browsers   The ids of the browser-based clients.
     */
    JwtFederatedBrokerHook(
        final JwtEncoder encoder, final String rolesClaim, final Duration lifetime, final Clock clock,
        final @Nullable String cookie, final Set<String> browsers) {

        this.encoder = encoder;
        this.rolesClaim = rolesClaim;
        this.lifetime = lifetime;
        this.clock = clock;
        this.bearerTokenCookie = cookie;
        this.browserClients = Set.copyOf(browsers);
    }

    /**
     * Issues a signed bearer token for the linked account.
     *
     * @param  linked  The linked account.
     * @param  handoff The redeemed sign-in.
     * @return         The bearer credential, with the token's cookie for a
     *                 browser client when the chain reads one.
     */
    @Override
    public FederatedCredential complete(final LinkedAccount linked, final FederatedHandoff handoff) {

        final Principal account = linked.principal();
        final Instant now = clock.instant();
        final JwtClaimsSet claims = JwtClaimsSet.builder()
            .subject(account.id())
            .audience(List.of(handoff.clientId()))
            .issuedAt(now)
            .expiresAt(now.plus(lifetime))
            .claim(NAME_CLAIM, account.name())
            .claim(rolesClaim, unprefixed(account))
            .build();
        final JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        final String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        final FederatedCredential credential = FederatedCredential.bearer(token, lifetime);
        final String cookie = bearerTokenCookie;

        if (cookie == null || !browserClients.contains(handoff.clientId())) {

            return credential;
        }

        return credential.withCookie(FederatedCookie.of(cookie, token, lifetime));
    }

    /**
     * The account's roles as the roles claim carries them.
     *
     * <p>
     * The chain prefixes every role it reads, so a linker that answered
     * {@code ROLE_ADMIN} would otherwise grant {@code ROLE_ROLE_ADMIN}, which
     * matches nothing.
     * </p>
     *
     * @param  account The linked account.
     * @return         Its roles without the authority prefix, in order.
     */
    private static List<String> unprefixed(final Principal account) {

        final List<String> roles = new ArrayList<>(account.roles().size());

        for (final String role: account.roles()) {

            if (role.startsWith(ROLE_PREFIX)) {

                roles.add(role.substring(ROLE_PREFIX.length()));
            } else {

                roles.add(role);
            }
        }

        return List.copyOf(roles);
    }
}
