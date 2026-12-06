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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.federated;

import java.net.URI;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.BrowserResponse;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedSignInBrowser;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.StubIdentityProvider;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for signing in through an OpenID Connect
 * provider, over the real reactive stack (WebFlux and R2DBC), a real
 * PostgreSQL database and a stub provider.
 *
 * <p>
 * The stub stands in for Google under the example's own {@code google}
 * registration: only its issuer is pointed elsewhere, and the application
 * discovers every endpoint from it as it would from Google. Everything between
 * the browser and the provider is real — the redirect a browser gets instead
 * of {@code 401}, Spring Security's {@code state}, nonce and PKCE, the code
 * exchange with the client's credentials, the ID-token signature check, the
 * example's non-blocking account link, and the web session that follows.
 * </p>
 *
 * <p>
 * The failure cases are the ones a person meets: a provider identity the
 * application has no account for, consent refused at the provider, a callback
 * whose {@code state} is not the one issued, and a code the provider will not
 * honour. Each must land on the sign-in page — which offers the provider
 * again — and none may leave a session behind.
 * </p>
 *
 * <p>
 * The session a sign-in opens rides on a cookie the browser attaches by
 * itself, so a write carried by it must also present the anti-forgery token
 * issued to that session: without it the write is exactly what a request
 * forged by another site looks like, and is refused. A write presenting a
 * bearer token is never asked for one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, PrincipalProbeController.class,
    CsrfProbeController.class
})
class FederatedSignInFT {

    /** The example's registration, pointed at the stub. */
    private static final String GOOGLE = "google";

    /** The subject the example links to an account (see {@code application.properties}). */
    private static final String LINKED_SUBJECT = "104397823409128374";

    /** A subject the example has no account for. */
    private static final String UNKNOWN_SUBJECT = "555000111222333444";

    /** The generated, {@code @Secured} collection a browser asks for. */
    private static final String NOTES = "/api/notes";

    /** Reports who the session belongs to. */
    private static final String PROBE = "/api/principal-probe";

    /** Where every failed sign-in lands. */
    private static final String SIGN_IN_FAILED = "/login?error";

    /** The HTTP status of an unauthenticated API call. */
    private static final int UNAUTHORIZED = 401;

    /** The HTTP status of a served request. */
    private static final int OK = 200;

    /** The HTTP status of a created row. */
    private static final int CREATED = 201;

    /** The HTTP status of a refused request. */
    private static final int FORBIDDEN = 403;

    /** Hands the session's anti-forgery token over, as {@code header:token}. */
    private static final String CSRF_PROBE = "/api/csrf-probe";

    /** A note to write. */
    private static final String NOTE_JSON = "{\"text\":\"Written after signing in\"}";

    /** The roles the linked account carries, for the bearer-token caller. */
    private static final String[] ACCOUNT_ROLES = {
        "ADMIN", "USER"
    };

    /** The provider every sign-in goes through. */
    private static final StubIdentityProvider PROVIDER = StubIdentityProvider.start();

    /** The port the application listens on. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token a script presents instead of a session. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** A browser with no cookies, fresh for each test. */
    private FederatedSignInBrowser browser;

    @DynamicPropertySource
    static void pointGoogleAtTheStub(final DynamicPropertyRegistry registry) {

        PROVIDER.registerAs(GOOGLE, registry);
    }

    @AfterAll
    static void stopProvider() {

        PROVIDER.close();
    }

    @BeforeEach
    void openFreshBrowser() {

        browser = new FederatedSignInBrowser(port);
        PROVIDER.signsIn(LINKED_SUBJECT);
    }

    @Test
    void shouldAnswerUnauthorizedWhenScriptCallsWithoutSession() {

        final BrowserResponse response = browser.fetch(NOTES);

        assertThat(response.status()).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldSendProofKeyWhenBrowserIsSentToProvider() {

        browser.returnFromProvider(GOOGLE);

        assertThat(PROVIDER.lastAuthorizationRequest()).containsEntry("code_challenge_method", "S256");
    }

    @Test
    void shouldReturnBrowserToThePageItAskedForWhenSignInSucceeds() {

        final BrowserResponse toSignIn = browser.navigate(NOTES);
        final BrowserResponse toProvider = browser.follow(toSignIn);
        final BrowserResponse backFromProvider = browser.follow(toProvider);

        final BrowserResponse afterCallback = browser.follow(backFromProvider);

        assertThat(afterCallback.redirectTarget().getPath()).isEqualTo(NOTES);
    }

    @Test
    void shouldNameSessionAfterLinkedAccountWhenSignInSucceeds() {

        browser.signInThrough(GOOGLE);

        final BrowserResponse principal = browser.fetch(PROBE);

        assertThat(principal.body()).isEqualTo(GOOGLE + ":" + LINKED_SUBJECT);
    }

    @Test
    void shouldServeSecuredEndpointWhenSignedIn() {

        browser.signInThrough(GOOGLE);

        final BrowserResponse notes = browser.fetch(NOTES);

        assertThat(notes.status()).isEqualTo(OK);
    }

    @Test
    void shouldReturnToSignInPageWhenNoAccountIsLinked() {

        PROVIDER.signsIn(UNKNOWN_SUBJECT);

        final BrowserResponse afterCallback = browser.signInThrough(GOOGLE);

        assertThat(afterCallback.redirectTarget().toString()).endsWith(SIGN_IN_FAILED);
    }

    @Test
    void shouldLeaveBrowserSignedOutWhenNoAccountIsLinked() {

        PROVIDER.signsIn(UNKNOWN_SUBJECT);
        browser.signInThrough(GOOGLE);

        final BrowserResponse notes = browser.fetch(NOTES);

        assertThat(notes.status()).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldReturnToSignInPageWhenPersonDeniesConsent() {

        PROVIDER.deniesConsent();

        final BrowserResponse afterCallback = browser.signInThrough(GOOGLE);

        assertThat(afterCallback.redirectTarget().toString()).endsWith(SIGN_IN_FAILED);
    }

    @Test
    void shouldReturnToSignInPageWhenStateDoesNotMatch() {

        final URI forged
            = FederatedSignInBrowser.replacingParameter(browser.returnFromProvider(GOOGLE), "state", "forged-state");

        final BrowserResponse afterCallback = browser.navigate(forged.toString());

        assertThat(afterCallback.redirectTarget().toString()).endsWith(SIGN_IN_FAILED);
    }

    @Test
    void shouldReturnToSignInPageWhenProviderRefusesCode() {

        PROVIDER.refusesCode();

        final BrowserResponse afterCallback = browser.signInThrough(GOOGLE);

        assertThat(afterCallback.redirectTarget().toString()).endsWith(SIGN_IN_FAILED);
    }

    @Test
    void shouldOfferProviderAgainWhenSignInFailed() {

        PROVIDER.deniesConsent();
        final BrowserResponse afterCallback = browser.signInThrough(GOOGLE);

        final BrowserResponse signInPage = browser.follow(afterCallback);

        assertThat(signInPage.body()).contains(FederatedSignInBrowser.AUTHORIZATION_PATH + GOOGLE);
    }

    @Test
    void shouldRefuseSessionWriteWithoutTokenAsForgedRequestWouldBe() {

        browser.signInThrough(GOOGLE);

        final BrowserResponse forged = browser.submit(NOTES, NOTE_JSON, Map.of());

        assertThat(forged.status()).isEqualTo(FORBIDDEN);
    }

    @Test
    void shouldAcceptSessionWriteWithTokenIssuedToSession() {

        browser.signInThrough(GOOGLE);
        final String[] token = browser.fetch(CSRF_PROBE).body().split(":", 2);

        final BrowserResponse created = browser.submit(NOTES, NOTE_JSON, Map.of(token[0], token[1]));

        assertThat(created.status()).isEqualTo(CREATED);
    }

    @Test
    void shouldAcceptBearerWriteWithoutToken() {

        final String bearer = "Bearer " + jwtTestFactory.mintForRoles(ACCOUNT_ROLES);

        final BrowserResponse created = browser.submit(NOTES, NOTE_JSON, Map.of(HttpHeaders.AUTHORIZATION, bearer));

        assertThat(created.status()).isEqualTo(CREATED);
    }
}
