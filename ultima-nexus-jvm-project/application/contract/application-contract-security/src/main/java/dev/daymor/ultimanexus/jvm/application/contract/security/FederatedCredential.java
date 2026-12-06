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

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The application's own credential, issued to an installed client once it
 * has redeemed a provider sign-in.
 *
 * <p>
 * Shaped after an OAuth 2.0 token response (RFC 6749 §5.1) because that is
 * what the redemption endpoint answers with: {@code access_token},
 * {@code token_type}, {@code expires_in} and {@code refresh_token}, plus any
 * extra parameters the application wants the client to have. The provider's
 * own tokens never appear here — the client receives only what this
 * application issued.
 * </p>
 *
 * <p>
 * A credential may also carry cookies, which the broker sets on the token
 * response beside the body — a way to hand a browser client something script
 * must not read. See {@link #withCookie(FederatedCookie)}.
 * </p>
 *
 * {@snippet :
 *
 * FederatedCredential credential = FederatedCredential.bearer(jwt.getTokenValue(), Duration.ofMinutes(15));
 * }
 *
 * @param  accessToken          The credential the client presents on each
 *                              request. Never blank.
 * @param  tokenType            How it is presented — {@code Bearer} for a
 *                              bearer token. Never blank.
 * @param  expiresIn            How long the access token is valid, or
 *                              {@code null} when it is not stated.
 * @param  refreshToken         A token that obtains a new access token, or
 *                              {@code null} when none is issued.
 * @param  additionalParameters Further response parameters,
 *                              insertion-ordered. May not reuse a standard
 *                              parameter's name.
 * @param  cookies              The cookies the token response sets, in the
 *                              order they are written; no two address the
 *                              same stored cookie.
 * @author                      Malcolm Rozé
 * @see                         FederatedBrokerHook
 * @since                       0.9.0
 */
public record FederatedCredential(
    String accessToken, String tokenType, @Nullable Duration expiresIn, @Nullable String refreshToken,
    Map<String, String> additionalParameters, List<FederatedCookie> cookies) {

    /** The token type of a bearer token (RFC 6750). */
    public static final String BEARER = "Bearer";

    /** The response parameters the record's own components are written as. */
    private static final Set<String> STANDARD_PARAMETERS
        = Set.of("access_token", "token_type", "expires_in", "refresh_token");

    /**
     * Canonical constructor validating the credential and copying the extra
     * parameters to an order-preserving immutable view.
     *
     * @param  accessToken              The access token.
     * @param  tokenType                The token type.
     * @param  expiresIn                The access token's lifetime, or
     *                                  {@code null}.
     * @param  refreshToken             The refresh token, or {@code null}.
     * @param  additionalParameters     Further response parameters.
     * @param  cookies                  The cookies the response sets.
     * @throws IllegalArgumentException When the access token or its type is
     *                                  blank, the lifetime is not positive,
     *                                  an extra parameter reuses a standard
     *                                  name, or two cookies address the same
     *                                  stored cookie.
     */
    public FederatedCredential {

        Objects.requireNonNull(accessToken, "accessToken");
        Objects.requireNonNull(tokenType, "tokenType");
        Objects.requireNonNull(additionalParameters, "additionalParameters");
        Objects.requireNonNull(cookies, "cookies");

        if (accessToken.isBlank() || tokenType.isBlank()) {

            throw new IllegalArgumentException("A federated credential needs an access token and its type.");
        }

        if (expiresIn != null && (expiresIn.isNegative() || expiresIn.isZero())) {

            throw new IllegalArgumentException("A federated credential's lifetime must be positive.");
        }

        for (final String name: additionalParameters.keySet()) {

            if (STANDARD_PARAMETERS.contains(name)) {

                throw new IllegalArgumentException(
                    "The extra parameter '" + name + "' would overwrite the standard one of that name.");
            }
        }
        additionalParameters = Collections.unmodifiableMap(new LinkedHashMap<>(additionalParameters));
        cookies = List.copyOf(cookies);

        for (int index = 0; index < cookies.size(); index++) {

            for (int later = index + 1; later < cookies.size(); later++) {

                if (cookies.get(index).addressesSameAs(cookies.get(later))) {

                    throw new IllegalArgumentException("The cookie '"
                        + cookies.get(later).name()
                        + "' is set twice for the same path and domain; the browser would keep only the last.");
                }
            }
        }
    }

    /**
     * A bearer access token with a stated lifetime and nothing else.
     *
     * {@snippet :
     *
     * return FederatedCredential.bearer(sessions.open(account.id()), Duration.ofMinutes(15));
     * }
     *
     * @param  accessToken The access token.
     * @param  expiresIn   How long it is valid.
     * @return             The credential.
     */
    public static FederatedCredential bearer(final String accessToken, final Duration expiresIn) {

        return new FederatedCredential(accessToken, BEARER, expiresIn, null, Map.of(), List.of());
    }

    /**
     * This credential, with a refresh token.
     *
     * {@snippet :
     *
     * final FederatedCredential access = FederatedCredential.bearer(pair.accessToken(), Duration.ofMinutes(15));
     *
     * return access.withRefreshToken(pair.refreshToken());
     * }
     *
     * @param  token The refresh token.
     * @return       The credential.
     */
    public FederatedCredential withRefreshToken(final String token) {

        return new FederatedCredential(accessToken, tokenType, expiresIn, token, additionalParameters, cookies);
    }

    /**
     * This credential, with a cookie the token response also sets.
     *
     * <p>
     * The broker writes each cookie as a {@code Set-Cookie} header on the
     * response that carries the credential, so a browser client receives it
     * without a second request.
     * </p>
     *
     * {@snippet :
     *
     * return credential
     *     .withCookie(FederatedCookie.of("media_access", pair.accessToken(), lifetime).withPath("/api/media"));
     * }
     *
     * @param  cookie                   The cookie.
     * @return                          The credential.
     * @throws IllegalArgumentException When the credential already sets a
     *                                  cookie with the same name, path and
     *                                  domain.
     */
    public FederatedCredential withCookie(final FederatedCookie cookie) {

        final List<FederatedCookie> withIt = new ArrayList<>(cookies);
        withIt.add(Objects.requireNonNull(cookie, "cookie"));

        return new FederatedCredential(accessToken, tokenType, expiresIn, refreshToken, additionalParameters, withIt);
    }
}
