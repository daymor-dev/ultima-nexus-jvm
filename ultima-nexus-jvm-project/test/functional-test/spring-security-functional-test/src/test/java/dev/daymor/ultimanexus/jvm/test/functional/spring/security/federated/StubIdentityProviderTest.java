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
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import com.nimbusds.jose.util.JSONObjectUtils;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StubIdentityProvider}: that it holds an application to
 * what a real provider does, so a functional test passing against it means
 * the application completed a real authorization-code flow.
 *
 * <p>
 * Driven over HTTP with the JDK client, which follows no redirect, so every
 * answer the provider gives is observed as sent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StubIdentityProviderTest {

    /** The verifier of RFC 7636 Appendix B. */
    private static final String VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";

    /** The S256 challenge RFC 7636 Appendix B derives from {@link #VERIFIER}. */
    private static final String CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

    /** Where the application under test would receive the code. */
    private static final String CALLBACK = "http://localhost:8080/login/oauth2/code/stub";

    /** The state the application under test would send. */
    private static final String STATE = "state-from-the-application";

    /** The person every sign-in authenticates. */
    private static final String SUBJECT = "104397823409128374";

    /** The parameter carrying the code back. */
    private static final String CODE = "code";

    /** The parameter carrying the redirect URI. */
    private static final String REDIRECT_URI = "redirect_uri";

    /** The header carrying credentials. */
    private static final String AUTHORIZATION = "Authorization";

    /** The token-response field carrying the access token. */
    private static final String ACCESS_TOKEN = "access_token";

    /** The claim saying the provider verified the email address. */
    private static final String EMAIL_VERIFIED = "email_verified";

    /** The claim carrying the display name. */
    private static final String NAME = "name";

    /** The status of a refused token request. */
    private static final int BAD_REQUEST = 400;

    /** The status of a request from an unknown client. */
    private static final int UNAUTHORIZED = 401;

    /** The provider under test, one per test. */
    private final StubIdentityProvider provider = StubIdentityProvider.start();

    /** A client following no redirect. */
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @AfterEach
    void stopProvider() {

        provider.close();
    }

    @Test
    void shouldPublishItsIssuerWhenDiscovered() throws IOException, InterruptedException {

        final HttpResponse<String> response = get(provider.issuer() + "/.well-known/openid-configuration");

        assertThat(json(response.body())).containsEntry("issuer", provider.issuer());
    }

    @Test
    void shouldSendBrowserBackWithCodeAndStateWhenPersonConsents() throws IOException, InterruptedException {

        provider.signsIn(SUBJECT);

        final String back = authorize(CHALLENGE);

        assertThat(back).startsWith(CALLBACK + "?code=").endsWith("&state=" + STATE);
    }

    @Test
    void shouldSendBrowserBackWithAccessDeniedWhenConsentIsRefused() throws IOException, InterruptedException {

        provider.signsIn(SUBJECT);
        provider.deniesConsent();

        final String back = authorize(CHALLENGE);

        assertThat(back).isEqualTo(CALLBACK + "?error=access_denied&state=" + STATE);
    }

    @Test
    void shouldIssueSignedIdTokenWhenCodeIsExchangedWithItsVerifier() throws IOException, InterruptedException {

        provider.signsIn(SUBJECT);
        final String code = codeFrom(authorize(CHALLENGE));

        final HttpResponse<String> response = exchange(code, VERIFIER, StubIdentityProvider.CLIENT_SECRET);

        assertThat(json(response.body())).containsKeys(ACCESS_TOKEN, "id_token");
    }

    @Test
    void shouldRefuseExchangeWhenVerifierDoesNotProveTheChallenge() throws IOException, InterruptedException {

        provider.signsIn(SUBJECT);
        final String code = codeFrom(authorize(CHALLENGE));

        final HttpResponse<String> response = exchange(code, "not-the-verifier", StubIdentityProvider.CLIENT_SECRET);

        assertThat(response.statusCode()).isEqualTo(BAD_REQUEST);
    }

    @Test
    void shouldRefuseSecondExchangeOfTheSameCode() throws IOException, InterruptedException {

        provider.signsIn(SUBJECT);
        final String code = codeFrom(authorize(CHALLENGE));
        exchange(code, VERIFIER, StubIdentityProvider.CLIENT_SECRET);

        final HttpResponse<String> second = exchange(code, VERIFIER, StubIdentityProvider.CLIENT_SECRET);

        assertThat(second.statusCode()).isEqualTo(BAD_REQUEST);
    }

    @Test
    void shouldRefuseExchangeWhenClientSecretIsWrong() throws IOException, InterruptedException {

        provider.signsIn(SUBJECT);
        final String code = codeFrom(authorize(CHALLENGE));

        final HttpResponse<String> response = exchange(code, VERIFIER, "not-the-secret");

        assertThat(response.statusCode()).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldAnswerUserInfoForTheAccessTokenIssued() throws IOException, InterruptedException {

        provider.signsIn(SUBJECT);

        assertThat(userInfo()).containsEntry("sub", SUBJECT);
    }

    @Test
    void shouldAnswerChosenClaimsAndLeaveOutRemovedOnes() throws IOException, InterruptedException {

        final Map<String, @Nullable Object> claims = new HashMap<>();
        claims.put(EMAIL_VERIFIED, false);
        claims.put(NAME, null);

        provider.signsIn(SUBJECT, claims);

        // An unverified address is what a linking policy must refuse to match on; the stub has to be able
        // to present one, or the refusal can only be tested with a hand-written provider.
        assertThat(userInfo()).containsEntry(EMAIL_VERIFIED, false).doesNotContainKey(NAME);
    }

    private Map<String, Object> userInfo() throws IOException, InterruptedException {

        final String code = codeFrom(authorize(CHALLENGE));
        final Object accessToken
            = json(exchange(code, VERIFIER, StubIdentityProvider.CLIENT_SECRET).body()).get(ACCESS_TOKEN);
        final HttpResponse<String> response
            = http.send(HttpRequest.newBuilder(URI.create(provider.issuer() + "/userinfo"))
                .header(AUTHORIZATION, "Bearer " + accessToken)
                .build(), HttpResponse.BodyHandlers.ofString());

        return json(response.body());
    }

    private String authorize(final String challenge) throws IOException, InterruptedException {

        final Map<String, String> query = new LinkedHashMap<>();
        query.put("response_type", CODE);
        query.put("client_id", StubIdentityProvider.CLIENT_ID);
        query.put("scope", "openid profile email");
        query.put(REDIRECT_URI, CALLBACK);
        query.put("state", STATE);
        query.put("code_challenge", challenge);
        query.put("code_challenge_method", "S256");

        return get(StubHttp.withParameters(provider.authorizationEndpoint(), query)).headers()
            .firstValue("Location")
            .orElseThrow();
    }

    private HttpResponse<String> exchange(final String code, final String verifier, final String secret)
        throws IOException, InterruptedException {

        final Map<String, String> form = new LinkedHashMap<>();
        form.put("grant_type", "authorization_code");
        form.put(CODE, code);
        form.put(REDIRECT_URI, CALLBACK);
        form.put("code_verifier", verifier);
        final String credentials = Base64.getEncoder()
            .encodeToString((StubIdentityProvider.CLIENT_ID + ":" + secret).getBytes(StandardCharsets.UTF_8));

        return http.send(HttpRequest.newBuilder(URI.create(provider.issuer() + "/token"))
            .header(AUTHORIZATION, "Basic " + credentials)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(StubHttp.encoded(form)))
            .build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(final String url) throws IOException, InterruptedException {

        return http.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String codeFrom(final String callback) {

        return StubHttp.parameters(URI.create(callback).getRawQuery()).get(CODE);
    }

    private static Map<String, Object> json(final String body) {

        try {

            return JSONObjectUtils.parse(body);
        } catch (final ParseException cause) {

            throw new IllegalStateException("The provider answered something other than JSON: " + body, cause);
        }
    }
}
