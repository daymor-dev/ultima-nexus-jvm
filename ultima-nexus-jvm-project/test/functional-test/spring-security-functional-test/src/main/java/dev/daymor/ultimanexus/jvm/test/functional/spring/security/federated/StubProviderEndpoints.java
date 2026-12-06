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

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

/**
 * The endpoints the stub provider serves, and what they are set to do with the
 * next sign-in.
 *
 * {@snippet :
 *
 * StubProviderEndpoints endpoints = new StubProviderEndpoints(issuer, "client", "secret");
 * endpoints.mountOn(server);
 * endpoints.consentFor(Map.of("sub", "104397823409128374"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StubProviderEndpoints {

    /** Where a browser is sent to sign in. */
    static final String AUTHORIZE_PATH = "/authorize";

    /** The scopes the provider offers. */
    static final List<String> SCOPES = List.of("openid", "profile", "email");

    /** Where the application exchanges a code. */
    private static final String TOKEN_PATH = "/token";

    /** Where the application reads the person's claims. */
    private static final String USER_INFO_PATH = "/userinfo";

    /** Where the application reads the ID-token signing key. */
    private static final String KEYS_PATH = "/jwks";

    /** Where the application discovers every endpoint from the issuer. */
    private static final String DISCOVERY_PATH = "/.well-known/openid-configuration";

    /** The query parameter carrying the redirect URI. */
    private static final String REDIRECT_URI = "redirect_uri";

    /** The query parameter carrying the application's state. */
    private static final String STATE = "state";

    /** The query and form parameter carrying the authorization code. */
    private static final String CODE = "code";

    /** The field of an OAuth 2.0 error response naming the error. */
    private static final String ERROR = "error";

    /** The issuer identifier, the provider's base URL. */
    private final String issuerUri;

    /** The client secret the token endpoint requires. */
    private final String clientSecret;

    /** Issues and checks codes and tokens. */
    private final StubTokenIssuer tokens;

    /** The person the next sign-in authenticates. */
    private final AtomicReference<Map<String, Object>> person = new AtomicReference<>(Map.of());

    /** What the next sign-in does. */
    private final AtomicReference<Outcome> outcome = new AtomicReference<>(Outcome.CONSENT);

    /** The parameters of the last authorization request received. */
    private final AtomicReference<Map<String, String>> lastAuthorizationRequest = new AtomicReference<>(Map.of());

    /** How many code exchanges were attempted. */
    private final AtomicInteger exchanges = new AtomicInteger();

    /**
     * Creates the endpoints.
     *
     * @param issuer   The issuer identifier, the provider's base URL.
     * @param clientId The client the provider knows.
     * @param secret   That client's secret.
     */
    StubProviderEndpoints(final String issuer, final String clientId, final String secret) {

        this.issuerUri = issuer;
        this.clientSecret = secret;
        this.tokens = StubTokenIssuer.create(issuer, clientId);
    }

    /**
     * Serves every endpoint from a server.
     *
     * @param server The server, not yet started.
     */
    void mountOn(final HttpServer server) {

        server.createContext(DISCOVERY_PATH, this::discovery);
        server.createContext(AUTHORIZE_PATH, this::authorize);
        server.createContext(TOKEN_PATH, this::token);
        server.createContext(USER_INFO_PATH, this::userInfo);
        server.createContext(KEYS_PATH, this::keys);
    }

    /**
     * Makes the next sign-ins authenticate a person with consent given and
     * the code honoured.
     *
     * @param claims The claims the person is known by.
     */
    void consentFor(final Map<String, Object> claims) {

        person.set(Map.copyOf(claims));
        outcome.set(Outcome.CONSENT);
    }

    /** Makes the next sign-in come back with consent refused. */
    void denyConsent() {

        outcome.set(Outcome.DENIED);
    }

    /** Makes the next code exchange fail. */
    void refuseCode() {

        outcome.set(Outcome.CODE_REFUSED);
    }

    /**
     * The parameters of the last authorization request received.
     *
     * @return The decoded parameters.
     */
    Map<String, String> lastAuthorization() {

        return lastAuthorizationRequest.get();
    }

    /**
     * How many code exchanges were attempted.
     *
     * @return The number of token requests received.
     */
    int exchangeCount() {

        return exchanges.get();
    }

    private void discovery(final HttpExchange exchange) throws IOException {

        final Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("issuer", issuerUri);
        metadata.put("authorization_endpoint", issuerUri + AUTHORIZE_PATH);
        metadata.put("token_endpoint", issuerUri + TOKEN_PATH);
        metadata.put("userinfo_endpoint", issuerUri + USER_INFO_PATH);
        metadata.put("jwks_uri", issuerUri + KEYS_PATH);
        metadata.put("scopes_supported", SCOPES);
        metadata.put("response_types_supported", List.of(CODE));
        metadata.put("grant_types_supported", List.of("authorization_code"));
        metadata.put("subject_types_supported", List.of("public"));
        metadata.put("id_token_signing_alg_values_supported", List.of(StubTokenIssuer.SIGNING_ALGORITHM));
        metadata.put("token_endpoint_auth_methods_supported", List.of("client_secret_basic"));
        metadata.put("code_challenge_methods_supported", List.of(StubTokenIssuer.CHALLENGE_METHOD));
        StubHttp.json(exchange, HttpStatus.OK, metadata);
    }

    private void authorize(final HttpExchange exchange) throws IOException {

        final Map<String, String> request = StubHttp.parameters(exchange.getRequestURI().getRawQuery());
        lastAuthorizationRequest.set(request);
        final String redirectUri = request.get(REDIRECT_URI);

        if (redirectUri == null) {

            StubHttp.json(exchange, HttpStatus.BAD_REQUEST, Map.of(ERROR, "invalid_request"));

            return;
        }
        final Map<String, String> answer = new LinkedHashMap<>();

        if (outcome.get() == Outcome.DENIED) {

            answer.put(ERROR, "access_denied");
        } else {

            answer.put(CODE, tokens.issueCode(request, person.get()));
        }
        answer.put(STATE, request.getOrDefault(STATE, ""));
        StubHttp.redirect(exchange, StubHttp.withParameters(redirectUri, answer));
    }

    private void token(final HttpExchange exchange) throws IOException {

        exchanges.incrementAndGet();

        if (!tokens.isClient(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION), clientSecret)) {

            StubHttp.json(exchange, HttpStatus.UNAUTHORIZED, Map.of(ERROR, "invalid_client"));

            return;
        }
        final Map<String, String> form = StubHttp.parameters(StubHttp.body(exchange));
        final Optional<Map<String, Object>> response = redeem(form);

        if (response.isPresent()) {

            StubHttp.json(exchange, HttpStatus.OK, response.get());
        } else {

            StubHttp.json(exchange, HttpStatus.BAD_REQUEST, Map.of(ERROR, "invalid_grant"));
        }
    }

    private Optional<Map<String, Object>> redeem(final Map<String, String> form) {

        if (outcome.get() == Outcome.CODE_REFUSED) {

            return Optional.empty();
        }

        return tokens.redeem(form.get(CODE), form.get(REDIRECT_URI), form.get("code_verifier"));
    }

    private void userInfo(final HttpExchange exchange) throws IOException {

        final Optional<Map<String, Object>> claims
            = tokens.claimsFor(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION));

        if (claims.isPresent()) {

            StubHttp.json(exchange, HttpStatus.OK, claims.get());
        } else {

            StubHttp.json(exchange, HttpStatus.UNAUTHORIZED, Map.of(ERROR, "invalid_token"));
        }
    }

    private void keys(final HttpExchange exchange) throws IOException {

        StubHttp.json(exchange, HttpStatus.OK, tokens.publicKeys());
    }

    /** What the provider does with the next sign-in. */
    private enum Outcome {

        /** The person consents and the code is honoured. */
        CONSENT,

        /** The person refuses consent. */
        DENIED,

        /** The person consents, but the code exchange is refused. */
        CODE_REFUSED
    }
}
