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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.jspecify.annotations.Nullable;

/**
 * Issues and checks what the stub provider hands out: one-time authorization
 * codes, access tokens, and signed ID tokens.
 *
 * <p>
 * A code is bound to the redirect URI and the PKCE challenge it was issued
 * with and is spent by its first exchange, whatever the outcome — the checks
 * RFC 6749 §4.1.3 and RFC 7636 §4.6 require of a real provider.
 * </p>
 *
 * {@snippet :
 *
 * StubTokenIssuer issuer = StubTokenIssuer.create("http://127.0.0.1:53682", "client");
 *
 * String code = issuer.issueCode(authorizationRequest, person);
 *
 * Optional<Map<String, Object>> tokens = issuer.redeem(code, redirectUri, verifier);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StubTokenIssuer {

    /** The algorithm ID tokens are signed with. */
    static final String SIGNING_ALGORITHM = JWSAlgorithm.RS256.getName();

    /** The only PKCE method accepted (RFC 9700 §2.1.1). */
    static final String CHALLENGE_METHOD = "S256";

    /** The size of the ID-token signing key. */
    private static final int KEY_SIZE_BITS = 2048;

    /** How long an access token and an ID token stay valid. */
    private static final Duration LIFETIME = Duration.ofMinutes(5);

    /** The entropy of every code and token handed out. */
    private static final int VALUE_BYTES = 32;

    /** The scope that makes a sign-in an OpenID Connect one, with an ID token. */
    private static final String OPENID_SCOPE = "openid";

    /** The parameter, and ID-token claim, carrying the OpenID Connect nonce. */
    private static final String NONCE = "nonce";

    /** The parameter, and token-response field, carrying the scopes. */
    private static final String SCOPE = "scope";

    /** The scheme prefix of client credentials in the token request. */
    private static final String BASIC_PREFIX = "Basic ";

    /** The scheme prefix of an access token presented to user-info. */
    private static final String BEARER_PREFIX = "Bearer ";

    /** The URL-safe encoding every code, token and challenge uses. */
    private static final Base64.Encoder URL_SAFE = Base64.getUrlEncoder().withoutPadding();

    /** The issuer identifier stamped on every ID token. */
    private final String issuerUri;

    /** The client every ID token is addressed to. */
    private final String clientId;

    /** The key ID tokens are signed with. */
    private final RSAKey signingKey;

    /** The source of every code and token. */
    private final SecureRandom random = new SecureRandom();

    /** The codes issued and not yet spent. */
    private final Map<String, Grant> codes = new ConcurrentHashMap<>();

    /** The claims each access token handed out reads. */
    private final Map<String, Map<String, Object>> accessTokens = new ConcurrentHashMap<>();

    private StubTokenIssuer(final String issuer, final String client, final RSAKey key) {

        this.issuerUri = issuer;
        this.clientId = client;
        this.signingKey = key;
    }

    /**
     * Creates an issuer with a fresh signing key.
     *
     * @param  issuer The issuer identifier.
     * @param  client The client ID tokens are addressed to.
     * @return        The issuer.
     */
    static StubTokenIssuer create(final String issuer, final String client) {

        try {

            return new StubTokenIssuer(issuer, client, new RSAKeyGenerator(KEY_SIZE_BITS).keyID("stub").generate());
        } catch (final JOSEException cause) {

            throw new IllegalStateException("The stub provider could not create its signing key.", cause);
        }
    }

    /**
     * Issues a code for an authorization request the person consented to.
     *
     * @param  request The authorization request's parameters.
     * @param  person  The claims the person is known by.
     * @return         The one-time code.
     */
    String issueCode(final Map<String, String> request, final Map<String, Object> person) {

        final String code = newValue();
        codes.put(code, new Grant(request.getOrDefault("redirect_uri", ""), request.get("code_challenge"),
            request.get(NONCE), request.getOrDefault(SCOPE, ""), person));

        return code;
    }

    /**
     * Exchanges a code for tokens, spending it.
     *
     * @param  code        The code presented.
     * @param  redirectUri The redirect URI presented with it.
     * @param  verifier    The PKCE verifier presented with it.
     * @return             The token response, or empty when any check fails.
     */
    Optional<Map<String, Object>>
        redeem(final @Nullable String code, final @Nullable String redirectUri, final @Nullable String verifier) {

        // An absent code looks up the empty one, which is never issued: the map refuses a null key.
        final @Nullable Grant grant = codes.remove(Objects.requireNonNullElse(code, ""));

        if (grant == null || !grant.redirectUri().equals(redirectUri) || !proves(grant.challenge(), verifier)) {

            return Optional.empty();
        }
        final String accessToken = newValue();
        accessTokens.put(accessToken, grant.person());

        final Map<String, Object> response = new LinkedHashMap<>();
        response.put("access_token", accessToken);
        response.put("token_type", "Bearer");
        response.put("expires_in", LIFETIME.toSeconds());
        response.put(SCOPE, grant.scope());

        if (List.of(grant.scope().split(" ")).contains(OPENID_SCOPE)) {

            response.put("id_token", idToken(grant));
        }

        return Optional.of(response);
    }

    /**
     * The claims an access token reads.
     *
     * @param  authorization The {@code Authorization} header presented.
     * @return               The claims, or empty for an unknown or absent
     *                       token.
     */
    Optional<Map<String, Object>> claimsFor(final @Nullable String authorization) {

        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {

            return Optional.empty();
        }

        return Optional.ofNullable(accessTokens.get(authorization.substring(BEARER_PREFIX.length())));
    }

    /**
     * Whether the {@code Authorization} header carries the client's own
     * credentials.
     *
     * @param  authorization The header presented.
     * @param  secret        The client secret expected.
     * @return               Whether the client authenticated.
     */
    boolean isClient(final @Nullable String authorization, final String secret) {

        if (authorization == null || !authorization.startsWith(BASIC_PREFIX)) {

            return false;
        }
        final String presented = new String(Base64.getDecoder().decode(authorization.substring(BASIC_PREFIX.length())),
            StandardCharsets.UTF_8);

        final String expected = clientId + ":" + secret;

        return expected.equals(presented);
    }

    /**
     * The key set an application verifies ID tokens with.
     *
     * @return The public keys, as a JSON object.
     */
    Map<String, Object> publicKeys() {

        return new JWKSet(signingKey.toPublicJWK()).toJSONObject();
    }

    /**
     * Signs the ID token for a redeemed grant.
     *
     * @param  grant The grant.
     * @return       The serialised, signed ID token.
     */
    private String idToken(final Grant grant) {

        final Instant now = Instant.now();
        final JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().issuer(issuerUri)
            .audience(clientId)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(LIFETIME)));
        grant.person().forEach(claims::claim);
        final String nonce = grant.nonce();

        if (nonce != null) {

            claims.claim(NONCE, nonce);
        }

        try {

            final SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID()).build(), claims.build());
            token.sign(new RSASSASigner(signingKey));

            return token.serialize();
        } catch (final JOSEException cause) {

            throw new IllegalStateException("The stub provider could not sign an ID token.", cause);
        }
    }

    /**
     * Whether a verifier proves the challenge a code was issued with.
     *
     * @param  challenge The challenge sent with the authorization request, or
     *                   {@code null} when the client used no PKCE.
     * @param  verifier  The verifier sent with the code.
     * @return           Whether the exchange may proceed.
     */
    private static boolean proves(final @Nullable String challenge, final @Nullable String verifier) {

        return challenge == null || verifier != null && challenge.equals(URL_SAFE.encodeToString(sha256(verifier)));
    }

    /**
     * Hashes a verifier as the S256 method prescribes.
     *
     * @param  verifier The verifier.
     * @return          Its SHA-256 digest.
     */
    private static byte[] sha256(final String verifier) {

        try {

            return MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
        } catch (final NoSuchAlgorithmException cause) {

            throw new IllegalStateException("Every Java platform provides SHA-256.", cause);
        }
    }

    /**
     * A fresh unguessable value.
     *
     * @return The value, URL-safe.
     */
    private String newValue() {

        final byte[] bytes = new byte[VALUE_BYTES];
        random.nextBytes(bytes);

        return URL_SAFE.encodeToString(bytes);
    }

    /**
     * What a code was issued for.
     *
     * @param redirectUri The redirect URI the code was sent to.
     * @param challenge   The PKCE challenge, or {@code null} without PKCE.
     * @param nonce       The OpenID Connect nonce, or {@code null} without one.
     * @param scope       The scopes granted, space-separated.
     * @param person      The claims the person is known by.
     */
    private record Grant(
        String redirectUri, @Nullable String challenge, @Nullable String nonce, String scope,
        Map<String, Object> person) {

        /**
         * Creates the grant with a defensive copy of the person's claims.
         *
         * @param redirectUri The redirect URI the code was sent to.
         * @param challenge   The PKCE challenge, or {@code null} without PKCE.
         * @param nonce       The OpenID Connect nonce, or {@code null} without
         *                    one.
         * @param scope       The scopes granted, space-separated.
         * @param person      The claims the person is known by.
         */
        private Grant {

            person = Map.copyOf(person);
        }
    }
}
