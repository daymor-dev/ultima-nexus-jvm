/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

import java.io.IOException;
import java.net.HttpCookie;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;

/**
 * A client of every account route, as a native app or as a browser page of the same origin.
 *
 * <p>
 * A native client sends no fetch metadata and carries its tokens itself. A browser client sends
 * {@code Sec-Fetch-Site}, keeps the cookies the application sets in a jar that honours their path and expiry, and
 * sends them back, as a browser does. Both read the answer's status, headers and body without raising for a refusal,
 * since a refusal is what many tests look for.
 * </p>
 *
 * {@snippet :
 *
 * AccountApi native = AccountApi.nativeClient(port);
 * AccountAnswer pair = native.signIn("malcolm", password);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountApi {

    /** Where the routes are mounted under the default API prefix. */
    public static final String DEFAULT_MOUNT = "/api/auth";

    /** The fetch-metadata header. */
    public static final String SITE = "Sec-Fetch-Site";

    /** The call comes from the page's own origin. */
    public static final String SAME_ORIGIN = "same-origin";

    /** The call comes from another site. */
    public static final String CROSS_SITE = "cross-site";

    /** The JSON field username. */
    private static final String USERNAME = "username";

    /** The JSON field email. */
    private static final String EMAIL = "email";

    /** The JSON field password. */
    private static final String PASSWORD = "password";

    /** The JSON field code. */
    private static final String CODE = "code";

    /** The JSON field refreshToken. */
    private static final String REFRESH_TOKEN = "refreshToken";

    /** The client talking to the application. */
    private final RestClient client = LocalServerRestClients.builder().build();

    /** The application's address. */
    private final URI application;

    /** Where the routes are mounted. */
    private final String mount;

    /** The fetch-metadata value this client sends, or {@code null} for a native client. */
    private final @Nullable String site;

    /** The cookies this client keeps. */
    private final CookieJar jar = new CookieJar();

    private AccountApi(final int port, final String mount, final @Nullable String site) {

        this.application = URI.create("http://localhost:" + port);
        this.mount = mount;
        this.site = site;
    }

    /**
     * A native client: no fetch metadata, no cookies.
     *
     * @param  port the application's port.
     * @return      the client.
     */
    public static AccountApi nativeClient(final int port) {

        return new AccountApi(port, DEFAULT_MOUNT, null);
    }

    /**
     * A browser page of the application's own origin.
     *
     * @param  port the application's port.
     * @return      the client.
     */
    public static AccountApi browser(final int port) {

        return new AccountApi(port, DEFAULT_MOUNT, SAME_ORIGIN);
    }

    /**
     * A client that sends the given fetch metadata, such as a page of another site.
     *
     * @param  port the application's port.
     * @param  site the {@code Sec-Fetch-Site} value.
     * @return      the client.
     */
    public static AccountApi withSite(final int port, final String site) {

        return new AccountApi(port, DEFAULT_MOUNT, site);
    }

    /**
     * The cookie the jar holds.
     *
     * @param  name the cookie's name.
     * @return      the cookie, or {@code null} when the jar holds none of that name.
     */
    public @Nullable HttpCookie cookie(final String name) {

        return jar.get(name);
    }

    /**
     * The routes that recover and change credentials and delete the account.
     *
     * @return the client of those routes, sharing this client's cookies.
     */
    public AccountCredentialsApi credentials() {

        return new AccountCredentialsApi(this);
    }

    /**
     * Registers an account.
     *
     * @param  username the username.
     * @param  email    the address.
     * @param  password the password.
     * @return          the answer.
     */
    public AccountAnswer register(final String username, final String email, final String password) {

        return send(HttpMethod.POST, AccountRoutes.REGISTER, null, JsonBodies.pair(USERNAME,
            username) + "," + JsonBodies.pair(EMAIL, email) + "," + JsonBodies.pair(PASSWORD, password));
    }

    /**
     * Confirms an address.
     *
     * @param  code the mailed code.
     * @return      the answer.
     */
    public AccountAnswer verifyEmail(final String code) {

        return send(HttpMethod.POST, AccountRoutes.EMAIL_VERIFY, null, JsonBodies.pair(CODE, code));
    }

    /**
     * Mails a new confirmation code.
     *
     * @param  email the address.
     * @return       the answer.
     */
    public AccountAnswer resendVerification(final String email) {

        return send(HttpMethod.POST, AccountRoutes.EMAIL_RESEND, null, JsonBodies.pair(EMAIL, email));
    }

    /**
     * Signs in.
     *
     * @param  username the username.
     * @param  password the password.
     * @return          the answer.
     */
    public AccountAnswer signIn(final String username, final String password) {

        return send(HttpMethod.POST, AccountRoutes.SIGN_IN, null,
            JsonBodies.pair(USERNAME, username) + "," + JsonBodies.pair(PASSWORD, password));
    }

    /**
     * Refreshes with a token in the body; with {@code null} the body is empty and a browser's cookie is used.
     *
     * @param  refreshToken the refresh token, or {@code null}.
     * @return              the answer.
     */
    public AccountAnswer refresh(final @Nullable String refreshToken) {

        if (refreshToken == null) {

            return send(HttpMethod.POST, AccountRoutes.REFRESH, null, null);
        }
        return send(HttpMethod.POST, AccountRoutes.REFRESH, null, JsonBodies.pair(REFRESH_TOKEN, refreshToken));
    }

    /**
     * Ends one session.
     *
     * @param  refreshToken the refresh token, or {@code null} to use a browser's cookie.
     * @return              the answer.
     */
    public AccountAnswer signOut(final @Nullable String refreshToken) {

        if (refreshToken == null) {

            return send(HttpMethod.POST, AccountRoutes.SIGN_OUT, null, null);
        }
        return send(HttpMethod.POST, AccountRoutes.SIGN_OUT, null, JsonBodies.pair(REFRESH_TOKEN, refreshToken));
    }

    /**
     * Ends every session of the account.
     *
     * @param  accessToken the access token.
     * @return             the answer.
     */
    public AccountAnswer signOutAll(final String accessToken) {

        return send(HttpMethod.POST, AccountRoutes.SIGN_OUT_ALL, accessToken, null);
    }

    /**
     * Proves the password again.
     *
     * @param  accessToken the access token.
     * @param  password    the current password.
     * @return             the answer.
     */
    public AccountAnswer reauthenticate(final String accessToken, final String password) {

        return send(HttpMethod.POST, AccountRoutes.REAUTHENTICATE, accessToken, JsonBodies.pair(PASSWORD, password));
    }

    /**
     * Reads the profile.
     *
     * @param  accessToken the access token.
     * @return             the answer.
     */
    public AccountAnswer profile(final String accessToken) {

        return send(HttpMethod.GET, AccountRoutes.ACCOUNT, accessToken, null);
    }

    /**
     * Lists the providers linked to the account.
     *
     * @param  accessToken the access token.
     * @return             the answer.
     */
    public AccountAnswer providers(final String accessToken) {

        return send(HttpMethod.GET, AccountRoutes.PROVIDERS, accessToken, null);
    }

    /**
     * Removes a provider from the account.
     *
     * @param  accessToken the access token, whose sign-in must be recent.
     * @param  provider    the provider's name.
     * @return             the answer.
     */
    public AccountAnswer removeProvider(final String accessToken, final String provider) {

        return send(HttpMethod.DELETE, AccountRoutes.PROVIDERS + "/" + provider, accessToken, null);
    }

    /**
     * Asks for any path of the application with a bearer token, such as a resource the account owns.
     *
     * @param  path        the path.
     * @param  accessToken the access token, or {@code null}.
     * @return             the answer.
     */
    public AccountAnswer get(final String path, final @Nullable String accessToken) {

        return exchange(HttpMethod.GET, application.resolve(path), accessToken, null);
    }

    /**
     * Posts a JSON body to any path of the application with a bearer token.
     *
     * @param  path        the path.
     * @param  accessToken the access token, or {@code null}.
     * @param  json        the body.
     * @return             the answer.
     */
    public AccountAnswer post(final String path, final @Nullable String accessToken, final String json) {

        return exchange(HttpMethod.POST, application.resolve(path), accessToken, json);
    }

    AccountAnswer send(
        final HttpMethod method, final String route, final @Nullable String accessToken,
        final @Nullable String fields) {

        String json = null;

        if (fields != null) {

            json = "{" + fields + "}";
        }
        return exchange(method, application.resolve(mount + route), accessToken, json);
    }

    private AccountAnswer exchange(
        final HttpMethod method, final URI target, final @Nullable String accessToken, final @Nullable String json) {

        final RestClient.RequestBodySpec request = client.method(method).uri(target).headers(headers -> {

            if (accessToken != null) {

                headers.setBearerAuth(accessToken);
            }

            if (site != null) {

                headers.set(SITE, site);
            }
            final String cookies = jar.headerFor(target.getPath());

            if (!cookies.isEmpty()) {

                headers.set(HttpHeaders.COOKIE, cookies);
            }
        });

        if (json != null) {

            request.contentType(MediaType.APPLICATION_JSON).body(json);
        }
        final AccountAnswer answer = request.exchangeForRequiredValue((sent, response) -> answerOf(response));

        if (site != null) {

            jar.remember(answer);
        }
        return answer;
    }

    private static AccountAnswer answerOf(final ClientHttpResponse response) throws IOException {

        final HttpHeaders received = response.getHeaders();
        final Map<String, List<String>> headers = new LinkedHashMap<>();

        for (final String name: received.headerNames()) {

            headers.put(name, received.getOrEmpty(name));
        }
        return new AccountAnswer(response.getStatusCode().value(), headers,
            new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8));
    }
}
