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
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.sun.net.httpserver.HttpServer;
import org.jspecify.annotations.Nullable;
import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * An OpenID Connect provider standing in for a real one, so a functional test
 * can drive the whole browser sign-in against the running application.
 *
 * <p>
 * An in-process HTTP server on a free loopback port serving every endpoint the
 * authorization-code flow touches: discovery, the authorization endpoint the
 * browser is sent to, the token endpoint the application exchanges the code
 * at, the user-info endpoint, and the key set the application verifies the ID
 * token with. It checks what a real provider checks — the client's
 * credentials, that a code is used once and only with the redirect URI it was
 * issued for, and the PKCE proof — so an application that skipped one of those
 * steps fails here as it would in production. No real provider, account or
 * client secret is involved.
 * </p>
 *
 * <p>
 * The authorization endpoint consents immediately, as a person clicking
 * "allow" would, unless {@link #deniesConsent()} was called; the token
 * endpoint refuses the code after {@link #refusesCode()}. Each
 * {@link #signsIn(String)} resets both.
 * </p>
 *
 * {@snippet :
 *
 * private static final StubIdentityProvider PROVIDER = StubIdentityProvider.start();
 *
 * @DynamicPropertySource
 * static void provider(DynamicPropertyRegistry registry) {
 *
 *     PROVIDER.registerAs("google", registry);
 * }
 *
 * @Test
 * void shouldSignIn() {
 *
 *     PROVIDER.signsIn("104397823409128374");
 *     BrowserResponse back = browser.signInThrough("google");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedSignInBrowser
 * @since  0.9.0
 */
public final class StubIdentityProvider implements AutoCloseable {

    /** The client id the application must present at the token endpoint. */
    public static final String CLIENT_ID = "functional-test-client";

    /**
     * The client secret the application must present at the token endpoint.
     * A fixture value known to both sides, never a credential at any real
     * provider.
     */
    public static final String CLIENT_SECRET = "functional-test-client-secret";

    /** The server answering every endpoint. */
    private final HttpServer server;

    /** The issuer identifier, the server's base URL. */
    private final String issuerUri;

    /** The endpoints, and what they do with the next sign-in. */
    private final StubProviderEndpoints endpoints;

    private StubIdentityProvider(final HttpServer running, final String issuer) {

        this.server = running;
        this.issuerUri = issuer;
        this.endpoints = new StubProviderEndpoints(issuer, CLIENT_ID, CLIENT_SECRET);
    }

    /**
     * Starts the provider on a free loopback port.
     *
     * {@snippet :
     *
     * private static final StubIdentityProvider PROVIDER = StubIdentityProvider.start();
     * }
     *
     * @return The running provider.
     */
    public static StubIdentityProvider start() {

        try {

            final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            final StubIdentityProvider provider = new StubIdentityProvider(server, baseUri(server.getAddress()));
            provider.endpoints.mountOn(server);
            server.start();

            return provider;
        } catch (final IOException cause) {

            throw new IllegalStateException("The stub identity provider could not start.", cause);
        }
    }

    /**
     * Points one of the application's client registrations at this provider,
     * through Spring Boot's own properties.
     *
     * <p>
     * Only the issuer is given; the application discovers every endpoint from
     * it, exactly as it would for a real OpenID Connect provider. Pointing a
     * well-known registration such as {@code google} here replaces the
     * endpoints Spring Boot would otherwise default to.
     * </p>
     *
     * {@snippet :
     *
     * @DynamicPropertySource
     * static void provider(DynamicPropertyRegistry registry) {
     *
     *     PROVIDER.registerAs("google", registry);
     * }
     * }
     *
     * @param registrationId The registration to point here.
     * @param registry       The test's dynamic properties.
     */
    public void registerAs(final String registrationId, final DynamicPropertyRegistry registry) {

        final String registration = "spring.security.oauth2.client.registration." + registrationId + ".";

        registry.add(registration + "client-id", () -> CLIENT_ID);
        registry.add(registration + "client-secret", () -> CLIENT_SECRET);
        registry.add(registration + "client-name", () -> registrationId);
        registry.add(registration + "scope", () -> String.join(",", StubProviderEndpoints.SCOPES));
        registry.add("spring.security.oauth2.client.provider." + registrationId + ".issuer-uri", () -> issuerUri);
    }

    /**
     * The issuer identifier, which is also the provider's base URL.
     *
     * {@snippet :
     *
     * String issuer = PROVIDER.issuer(); // http://127.0.0.1:53682
     * }
     *
     * @return The issuer.
     */
    public String issuer() {

        return issuerUri;
    }

    /**
     * The endpoint a browser is sent to in order to sign in.
     *
     * {@snippet :
     *
     * assertThat(toProvider.redirectTarget().toString()).startsWith(PROVIDER.authorizationEndpoint());
     * }
     *
     * @return The authorization endpoint's URL.
     */
    public String authorizationEndpoint() {

        return issuerUri + StubProviderEndpoints.AUTHORIZE_PATH;
    }

    /**
     * Makes the next sign-ins authenticate a person, with consent given and
     * the code honoured.
     *
     * <p>
     * The person carries a verified address derived from the subject, so a
     * linker that matches on addresses has one to read.
     * </p>
     *
     * {@snippet :
     *
     * PROVIDER.signsIn("104397823409128374");
     * }
     *
     * @param subject The provider's stable identifier for the person.
     */
    public void signsIn(final String subject) {

        signsIn(subject, Map.of());
    }

    /**
     * Makes the next sign-in consent as the given person, known by the given
     * claims.
     *
     * <p>
     * The claims replace the defaults {@link #signsIn(String)} gives for the
     * keys they name, and a key mapped to {@code null} is left out — so a test
     * can present an address the provider did not verify, or none at all, which
     * is what an account-linking policy must be tested against. The subject
     * always stays {@code sub}.
     * </p>
     *
     * {@snippet :
     *
     * Map<String, Object> unverified = new HashMap<>();
     * unverified.put("email", "victim@example.org");
     * unverified.put("email_verified", false);
     *
     * PROVIDER.signsIn("104397823409128374", unverified);
     * }
     *
     * @param subject The provider's stable identifier for the person.
     * @param claims  The claims to set, or to remove with a {@code null} value.
     */
    public void signsIn(final String subject, final Map<String, ? extends @Nullable Object> claims) {

        final Map<String, @Nullable Object> person = new LinkedHashMap<>();
        person.put("name", "Person " + subject);
        person.put("email", subject + "@people.stub.example");
        person.put("email_verified", Boolean.TRUE);
        person.putAll(claims);
        person.put("sub", subject);
        final Map<String, Object> present = new LinkedHashMap<>();
        person.forEach((name, value) -> {

            if (value != null) {

                present.put(name, value);
            }
        });
        endpoints.consentFor(present);
    }

    /**
     * Makes the next sign-in come back with the person having refused
     * consent, as {@code error=access_denied} (RFC 6749 §4.1.2.1).
     *
     * {@snippet :
     *
     * PROVIDER.deniesConsent();
     * }
     */
    public void deniesConsent() {

        endpoints.denyConsent();
    }

    /**
     * Makes the next code exchange fail with {@code invalid_grant}, as a
     * provider answers a code that expired or was already used.
     *
     * {@snippet :
     *
     * PROVIDER.refusesCode();
     * }
     */
    public void refusesCode() {

        endpoints.refuseCode();
    }

    /**
     * The parameters of the last authorization request, as the browser
     * delivered them.
     *
     * {@snippet :
     *
     * assertThat(PROVIDER.lastAuthorizationRequest()).containsEntry("code_challenge_method", "S256");
     * }
     *
     * @return The decoded parameters, empty before any sign-in.
     */
    public Map<String, String> lastAuthorizationRequest() {

        return endpoints.lastAuthorization();
    }

    /**
     * How many code exchanges the application attempted.
     *
     * {@snippet :
     *
     * assertThat(PROVIDER.codeExchanges()).isZero();
     * }
     *
     * @return The number of token requests received.
     */
    public int codeExchanges() {

        return endpoints.exchangeCount();
    }

    /** Stops the provider at once. */
    @Override
    public void close() {

        server.stop(0);
    }

    /**
     * The issuer URL for the bound address, built rather than spelled out so
     * an IPv6 loopback gets its brackets.
     *
     * @param  bound The address the server bound.
     * @return       The base URL.
     */
    private static String baseUri(final InetSocketAddress bound) {

        try {

            return new URI("http", null, bound.getAddress().getHostAddress(), bound.getPort(), null, null, null)
                .toString();
        } catch (final URISyntaxException cause) {

            throw new IllegalStateException("The stub provider's address is not a URI host.", cause);
        }
    }
}
