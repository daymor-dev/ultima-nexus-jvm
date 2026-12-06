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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;

/**
 * Plays an installed client — a desktop, mobile or single-page application —
 * signing in through the framework's broker mode, for functional tests.
 *
 * <p>
 * Everything a native client does is here and nothing more: it makes a fresh
 * PKCE verifier and {@code state}, opens the start address in a browser
 * ({@link FederatedSignInBrowser}), stops where the browser is sent to its
 * redirect URI, and redeems the code with a plain form post carrying no
 * cookie. The redirect URI is never contacted — in a real client it is the
 * app itself.
 * </p>
 *
 * {@snippet :
 *
 * FederatedBrokerClient client = new FederatedBrokerClient(port, "desktop", "http://127.0.0.1:53817/callback");
 * URI redirect = client.returnFromProvider(new FederatedSignInBrowser(port), "google");
 * FederatedBrokerClient.Redemption redeemed = client.redeem(redirect);
 *
 * assertThat(new FederatedAccountClient(port).fetchWithToken("/api/notes", redeemed.accessToken())).isEqualTo(200);
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedSignInBrowser
 * @see    FederatedAccountClient
 * @since  0.9.0
 */
public final class FederatedBrokerClient {

    /** Where a sign-in starts, with the provider in the last segment. */
    public static final String AUTHORIZE_BASE = "/oauth2/broker/authorize/";

    /** Where a code is redeemed. */
    public static final String TOKEN_PATH = "/oauth2/broker/token";

    /** Where a code issued to connect a provider is redeemed, with the signed-in caller's bearer token. */
    public static final String CONNECT_PATH = "/oauth2/broker/connect";

    /** The redirect parameter carrying the one-time code. */
    public static final String CODE_PARAMETER = "code";

    /** The redirect parameter carrying an OAuth error. */
    public static final String ERROR_PARAMETER = "error";

    /** The parameter echoing the client's {@code state}. */
    public static final String STATE_PARAMETER = "state";

    /** Finds the access token in a token response. */
    private static final Pattern ACCESS_TOKEN = Pattern.compile("\"access_token\":\"([^\"]+)\"");

    /** The redirect parameter carrying the redirect URI. */
    private static final String REDIRECT_URI = "redirect_uri";

    /** The parameter carrying the client's id. */
    private static final String CLIENT_ID = "client_id";

    /** The random bytes in a verifier and a {@code state}. */
    private static final int RANDOM_BYTES = 32;

    /** Encodes without padding, as RFC 7636 requires. */
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

    /** The random source verifiers are drawn from. */
    private static final SecureRandom RANDOM = new SecureRandom();

    /** The client talking to the application. */
    private final RestClient client = LocalServerRestClients.builder().build();

    /** The application's address. */
    private final URI application;

    /** The client's id, as registered. */
    private final String clientId;

    /** The redirect URI this client receives its code on. */
    private final String redirectUri;

    /** This attempt's PKCE verifier. */
    private final String verifier = randomValue();

    /** This attempt's {@code state}. */
    private final String state = randomValue();

    /**
     * Creates a client for one sign-in attempt.
     *
     * @param port        The port the application listens on.
     * @param clientId    The client's registered id.
     * @param redirectUri The redirect URI it receives its code on.
     */
    public FederatedBrokerClient(final int port, final String clientId, final String redirectUri) {

        this.application = URI.create("http://localhost:" + port);
        this.clientId = clientId;
        this.redirectUri = redirectUri;
    }

    /**
     * This attempt's PKCE verifier.
     *
     * {@snippet :
     *
     * String verifier = client.codeVerifier();
     * }
     *
     * @return The verifier.
     */
    public String codeVerifier() {

        return verifier;
    }

    /**
     * This attempt's {@code state}.
     *
     * {@snippet :
     *
     * String state = FederatedBrokerClient.parameter(redirect, FederatedBrokerClient.STATE_PARAMETER);
     *
     * boolean mine = state.equals(client.sentState());
     * }
     *
     * @return The {@code state}.
     */
    public String sentState() {

        return state;
    }

    /**
     * The start address, relative to the application, for a registration.
     *
     * {@snippet :
     *
     * BrowserResponse response = browser.navigate(client.startPath("google"));
     * }
     *
     * @param  registrationId The provider's registration id.
     * @return                The path and query the client opens in a
     *                        browser.
     */
    public String startPath(final String registrationId) {

        return StubHttp.withParameters(AUTHORIZE_BASE + registrationId, startQuery());
    }

    /**
     * The start address, relative to the application, for connecting a
     * provider to the account a signed-in person already has.
     *
     * {@snippet :
     *
     * BrowserResponse response = browser.navigate(client.connectStartPath("google"));
     * }
     *
     * @param  registrationId The provider's registration id.
     * @return                The path and query, asking for {@code intent=connect}.
     */
    public String connectStartPath(final String registrationId) {

        final Map<String, String> query = startQuery();
        query.put("intent", "connect");

        return StubHttp.withParameters(AUTHORIZE_BASE + registrationId, query);
    }

    /**
     * Drives a browser from the start address through the provider and back,
     * and returns where it is finally sent — the client's redirect URI with
     * the code, or with an error.
     *
     * {@snippet :
     *
     * URI redirect = client.returnFromProvider(browser, "google");
     *
     * String code = FederatedBrokerClient.parameter(redirect, FederatedBrokerClient.CODE_PARAMETER);
     * }
     *
     * @param  browser        The browser.
     * @param  registrationId The provider's registration id.
     * @return                The redirect to the client.
     */
    public URI returnFromProvider(final FederatedSignInBrowser browser, final String registrationId) {

        return roundTrip(browser, startPath(registrationId));
    }

    /**
     * Drives a browser through a connect round trip and returns where it is
     * finally sent — the client's redirect URI with a code only
     * {@link #connect(URI, String)} can spend, or with an error.
     *
     * {@snippet :
     *
     * URI redirect = client.returnFromProviderToConnect(browser, "google");
     *
     * int status = client.connect(redirect, accessToken);
     * }
     *
     * @param  browser        The browser.
     * @param  registrationId The provider's registration id.
     * @return                The redirect to the client.
     */
    public URI returnFromProviderToConnect(final FederatedSignInBrowser browser, final String registrationId) {

        return roundTrip(browser, connectStartPath(registrationId));
    }

    /**
     * Redeems a connect code for the signed-in caller the bearer token names.
     *
     * {@snippet :
     *
     * assertThat(client.connect(redirect, accessToken)).isEqualTo(204);
     * }
     *
     * @param  redirect    The redirect that carried the code.
     * @param  accessToken The signed-in caller's bearer token.
     * @return             The status: {@code 204} connected, {@code 409} the
     *                     provider account opens another account, {@code 400}
     *                     refused.
     */
    public int connect(final URI redirect, final String accessToken) {

        return client.post()
            .uri(application.resolve(CONNECT_PATH))
            .headers(headers -> headers.setBearerAuth(accessToken))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(StubHttp.encoded(redemptionForm(parameter(redirect, CODE_PARAMETER), verifier)))
            .exchangeForRequiredValue((request, response) -> response.getStatusCode().value());
    }

    private URI roundTrip(final FederatedSignInBrowser browser, final String start) {

        final BrowserResponse toSignIn = browser.navigate(start);
        final BrowserResponse toProvider = browser.follow(toSignIn);
        final BrowserResponse backFromProvider = browser.follow(toProvider);

        return browser.follow(backFromProvider).redirectTarget();
    }

    private Map<String, String> startQuery() {

        final Map<String, String> query = new LinkedHashMap<>();
        query.put(CLIENT_ID, clientId);
        query.put(REDIRECT_URI, redirectUri);
        query.put(STATE_PARAMETER, state);
        query.put("code_challenge", URL_ENCODER.encodeToString(sha256(verifier)));
        query.put("code_challenge_method", "S256");

        return query;
    }

    /**
     * One parameter of a redirect's query.
     *
     * {@snippet :
     *
     * String error = FederatedBrokerClient.parameter(redirect, FederatedBrokerClient.ERROR_PARAMETER);
     * }
     *
     * @param  redirect The redirect.
     * @param  name     The parameter.
     * @return          Its value, or an empty string when absent.
     */
    public static String parameter(final URI redirect, final String name) {

        return StubHttp.parameters(redirect.getRawQuery()).getOrDefault(name, "");
    }

    /**
     * Redeems the code a redirect carries, with this attempt's verifier.
     *
     * {@snippet :
     *
     * FederatedBrokerClient.Redemption redeemed = client.redeem(redirect);
     * }
     *
     * @param  redirect The redirect to the client.
     * @return          The redemption's answer.
     */
    public Redemption redeem(final URI redirect) {

        return redeem(parameter(redirect, CODE_PARAMETER), verifier);
    }

    /**
     * Redeems a code with a chosen verifier, as a client that intercepted the
     * code but holds no verifier would.
     *
     * {@snippet :
     *
     * FederatedBrokerClient.Redemption refused = client.redeem(code, "not-the-verifier-not-the-verifier-not-it!");
     * }
     *
     * @param  code         The code.
     * @param  codeVerifier The verifier presented.
     * @return              The redemption's answer.
     */
    public Redemption redeem(final String code, final String codeVerifier) {

        return client.post()
            .uri(application.resolve(TOKEN_PATH))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(StubHttp.encoded(redemptionForm(code, codeVerifier)))
            .exchangeForRequiredValue((request, response) -> Redemption.read(response));
    }

    private Map<String, String> redemptionForm(final String code, final String codeVerifier) {

        final Map<String, String> form = new LinkedHashMap<>();
        form.put("grant_type", "authorization_code");
        form.put(CODE_PARAMETER, code);
        form.put(CLIENT_ID, clientId);
        form.put(REDIRECT_URI, redirectUri);
        form.put("code_verifier", codeVerifier);

        return form;
    }

    /**
     * A fresh random value for a verifier or a {@code state}.
     *
     * @return 32 random bytes, unpadded base64url.
     */
    private static String randomValue() {

        final byte[] bytes = new byte[RANDOM_BYTES];
        RANDOM.nextBytes(bytes);

        return URL_ENCODER.encodeToString(bytes);
    }

    /**
     * The SHA-256 of a value's ASCII bytes.
     *
     * @param  value The value.
     * @return       The digest.
     */
    private static byte[] sha256(final String value) {

        try {

            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
        } catch (final NoSuchAlgorithmException absent) {

            throw new IllegalStateException("Every Java platform provides SHA-256, and this one does not.", absent);
        }
    }

    /**
     * What a redemption was answered with.
     *
     * {@snippet :
     *
     * assertThat(redeemed.status()).isEqualTo(200);
     * }
     *
     * @param  status       The HTTP status.
     * @param  cacheControl The {@code Cache-Control} header.
     * @param  body         The JSON body.
     * @param  setCookies   Every {@code Set-Cookie} header, in the order
     *                      the response carried them.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Redemption(int status, String cacheControl, String body, List<String> setCookies) {

        /**
         * Canonical constructor copying the cookie headers.
         *
         * @param status       The HTTP status.
         * @param cacheControl The {@code Cache-Control} header.
         * @param body         The JSON body.
         * @param setCookies   The {@code Set-Cookie} headers.
         */
        public Redemption {

            setCookies = List.copyOf(setCookies);
        }

        /**
         * A string claim of the access token, read from its payload without
         * checking the signature — the application's own chain checks that
         * when the token is presented.
         *
         * {@snippet :
         *
         * assertThat(redeemed.claim("sub")).isEqualTo("google:104397823409128374");
         * }
         *
         * @param  name                  The claim's name.
         * @return                       Its value, or an empty string when
         *                               absent.
         * @throws IllegalStateException When the body carries no token.
         */
        public String claim(final String name) {

            final String[] parts = accessToken().split("\\.");
            final String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            final Matcher found = Pattern.compile("\"" + Pattern.quote(name) + "\":\"([^\"]*)\"").matcher(payload);

            if (found.find()) {

                return found.group(1);
            }

            return "";
        }

        /**
         * The {@code Set-Cookie} header that sets a named cookie.
         *
         * {@snippet :
         *
         * assertThat(redeemed.cookieHeader("media")).containsIgnoringCase("HttpOnly").contains("Path=/api/media");
         * }
         *
         * @param  name                  The cookie's name.
         * @return                       The whole header value.
         * @throws IllegalStateException When the response set no cookie of that
         *                               name.
         */
        public String cookieHeader(final String name) {

            for (final String header: setCookies) {

                if (header.startsWith(name + "=")) {

                    return header;
                }
            }

            throw new IllegalStateException(answered() + " without setting cookie '" + name + "': " + setCookies);
        }

        /**
         * The access token the body carries.
         *
         * {@snippet :
         *
         * String token = redeemed.accessToken();
         * }
         *
         * @return                       The token.
         * @throws IllegalStateException When the body carries none.
         */
        public String accessToken() {

            final Matcher found = ACCESS_TOKEN.matcher(body);

            if (!found.find()) {

                throw new IllegalStateException(answered() + " without a token: " + body);
            }

            return found.group(1);
        }

        /**
         * How a refusal message starts: the status the redemption answered.
         *
         * @return The message's opening.
         */
        private String answered() {

            return "The redemption answered " + status;
        }

        /**
         * Reads a redemption's answer.
         *
         * @param  response    The response.
         * @return             The answer.
         * @throws IOException When the body cannot be read.
         */
        private static Redemption read(final ClientHttpResponse response) throws IOException {

            return new Redemption(response.getStatusCode().value(),
                String.valueOf(response.getHeaders().getCacheControl()),
                new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8),
                response.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE));
        }
    }
}
