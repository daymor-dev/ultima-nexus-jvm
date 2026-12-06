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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;

/**
 * Signs the short-lived access token.
 *
 * <p>
 * {@code sub} is the account's identifier and never its username: a subject must never change and never be handed
 * to somebody else, and a username does both. The username rides in {@code preferred_username} for display only.
 * {@code ver} is the account's session generation, which {@link SessionGenerationCheck} compares on every request.
 * {@code auth_time} is when the person last proved who they are, in epoch seconds; a refresh carries it unchanged
 * and only a password check advances it. {@code sid} names the sign-in the token belongs to.
 * </p>
 *
 * {@snippet :
 *
 * String token = issuer.accessToken(account, familyId, version, authenticatedAt);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class TokenIssuer {

    /** The claim carrying the roles. */
    public static final String ROLES_CLAIM = "roles";

    /** The claim carrying the username, for display. */
    public static final String USERNAME_CLAIM = "preferred_username";

    /** The claim carrying the session generation. */
    public static final String VERSION_CLAIM = "ver";

    /** The claim carrying when the person last authenticated, in epoch seconds. */
    public static final String AUTH_TIME_CLAIM = "auth_time";

    /** The claim carrying the sign-in the token belongs to. */
    public static final String SESSION_CLAIM = "sid";

    /** Signs the claims. */
    private final JwtEncoder encoder;

    /** Gives the access token's lifetime. */
    private final AccountSettings settings;

    /** Stamps the token. */
    private final Clock clock;

    /**
     * Creates the issuer.
     *
     * @param encoder  signs the claims; it must be configured for HS256 or a key the decoder verifies.
     * @param settings gives the access token's lifetime.
     * @param clock    stamps the token.
     */
    public TokenIssuer(final JwtEncoder encoder, final AccountSettings settings, final Clock clock) {

        this.encoder = Objects.requireNonNull(encoder, "encoder");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Signs an access token for an account.
     *
     * @param  account         the account.
     * @param  familyId        the sign-in the token belongs to.
     * @param  version         the account's session generation.
     * @param  authenticatedAt when the sign-in last authenticated, or {@code null} when unknown, which a step-up
     *                         reads as not recent.
     * @return                 the compact signed token.
     */
    public String accessToken(
        final Account account, final UUID familyId, final long version, final @Nullable Instant authenticatedAt) {

        final Instant now = clock.instant();
        final JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
            .subject(account.id().toString())
            .claim(USERNAME_CLAIM, account.username())
            .issuedAt(now)
            .expiresAt(now.plus(settings.accessLifetime()))
            .claim(ROLES_CLAIM, account.roles().stream().sorted().toList())
            .claim(VERSION_CLAIM, version)
            .claim(SESSION_CLAIM, familyId.toString());

        if (authenticatedAt != null) {

            claims.claim(AUTH_TIME_CLAIM, authenticatedAt.getEpochSecond());
        }
        final JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    AccountSettings lifetimes() {

        return settings;
    }

    Clock timeSource() {

        return clock;
    }
}
