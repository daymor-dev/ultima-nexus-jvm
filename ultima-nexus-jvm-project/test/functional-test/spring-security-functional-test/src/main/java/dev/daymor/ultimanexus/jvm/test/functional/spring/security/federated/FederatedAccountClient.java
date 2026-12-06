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

import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;

/**
 * Plays an installed client once the broker's sign-in is behind it — or
 * before it, when it only reads what is on offer — for functional tests.
 *
 * <p>
 * Where {@link FederatedBrokerClient} drives one sign-in attempt, this client
 * uses what that attempt handed out: it presents the bearer token or the
 * token cookie to a protected path, reads the providers on offer, and lists or
 * removes the identities attached to the signed-in account.
 * </p>
 *
 * {@snippet :
 *
 * FederatedAccountClient account = new FederatedAccountClient(port);
 *
 * assertThat(account.fetchWithToken("/api/notes", redeemed.accessToken())).isEqualTo(200);
 * assertThat(account.disconnect("github", redeemed.accessToken()).status()).isEqualTo(204);
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedBrokerClient
 * @since  0.9.0
 */
public final class FederatedAccountClient {

    /** Where any client reads the providers on offer. */
    public static final String PROVIDERS_PATH = "/oauth2/broker/providers";

    /**
     * Where a signed-in client lists its account's identities, and — with the
     * provider as a last segment — removes one.
     */
    public static final String CONNECTED_PATH = "/oauth2/broker/connected";

    /** The client talking to the application. */
    private final RestClient client = LocalServerRestClients.builder().build();

    /** The application's address. */
    private final URI application;

    /**
     * Creates a client for the application on a port.
     *
     * @param port The port the application listens on.
     */
    public FederatedAccountClient(final int port) {

        this.application = URI.create("http://localhost:" + port);
    }

    /**
     * Reads the providers on offer, as a signed-out client does before
     * drawing its buttons.
     *
     * {@snippet :
     *
     * assertThat(account.providers().body()).isEqualTo("{\"providers\":[\"google\"]}");
     * }
     *
     * @return The answer: {@code 200} with {@code {"providers":[...]}}.
     */
    public Answer providers() {

        return client.get()
            .uri(application.resolve(PROVIDERS_PATH))
            .exchangeForRequiredValue((request, response) -> answerOf(response));
    }

    /**
     * Lists the identities attached to the account the bearer token names.
     *
     * {@snippet :
     *
     * assertThat(account.connected(accessToken).body()).contains("\"provider\":\"github\"");
     * }
     *
     * @param  accessToken The signed-in caller's bearer token.
     * @return             The answer: {@code 200} with
     *                     {@code {"connected":[...]}}, or {@code 401}.
     */
    public Answer connected(final String accessToken) {

        return client.get()
            .uri(application.resolve(CONNECTED_PATH))
            .headers(headers -> headers.setBearerAuth(accessToken))
            .exchangeForRequiredValue((request, response) -> answerOf(response));
    }

    /**
     * Removes a provider from the account the bearer token names.
     *
     * {@snippet :
     *
     * assertThat(account.disconnect("github", accessToken).status()).isEqualTo(204);
     * }
     *
     * @param  registrationId The provider's registration id.
     * @param  accessToken    The signed-in caller's bearer token.
     * @return                The answer: {@code 204} removed, {@code 404} not
     *                        connected, {@code 409} kept as the account's only
     *                        way in.
     */
    public Answer disconnect(final String registrationId, final String accessToken) {

        return client.delete()
            .uri(application.resolve(CONNECTED_PATH + "/" + registrationId))
            .headers(headers -> headers.setBearerAuth(accessToken))
            .exchangeForRequiredValue((request, response) -> answerOf(response));
    }

    /**
     * Asks the application for a path with a bearer token, as the client
     * does once signed in.
     *
     * {@snippet :
     *
     * int status = account.fetchWithToken("/api/notes", redeemed.accessToken());
     * }
     *
     * @param  path        The path.
     * @param  accessToken The token.
     * @return             The status answered.
     */
    public int fetchWithToken(final String path, final String accessToken) {

        return client.get()
            .uri(application.resolve(path))
            .headers(headers -> headers.setBearerAuth(accessToken))
            .exchangeForRequiredValue((request, response) -> response.getStatusCode().value());
    }

    /**
     * Asks the application for a path presenting a cookie the redemption set,
     * as a browser's media element or download does: the cookie's
     * {@code name=value} pair and nothing else.
     *
     * {@snippet :
     *
     * int status = account.fetchWithCookie("/api/notes", redeemed.cookieHeader("access_token"));
     * }
     *
     * @param  path      The path.
     * @param  setCookie The {@code Set-Cookie} header the cookie was set with.
     * @return           The status answered.
     */
    public int fetchWithCookie(final String path, final String setCookie) {

        return client.get()
            .uri(application.resolve(path))
            .header(HttpHeaders.COOKIE, setCookie.split(";", 2)[0])
            .exchangeForRequiredValue((request, response) -> response.getStatusCode().value());
    }

    /**
     * Reads an account route's answer.
     *
     * @param  response    The response.
     * @return             The answer.
     * @throws IOException When the body cannot be read.
     */
    private static Answer answerOf(final ClientHttpResponse response) throws IOException {

        return new Answer(response.getStatusCode().value(), String.valueOf(response.getHeaders().getCacheControl()),
            new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8));
    }

    /**
     * What one of the account routes — the provider list, the connected list,
     * a removal — was answered with.
     *
     * {@snippet :
     *
     * FederatedAccountClient.Answer listed = account.connected(accessToken);
     *
     * assertThat(listed.status()).isEqualTo(200);
     * }
     *
     * @param  status       The HTTP status.
     * @param  cacheControl The {@code Cache-Control} header.
     * @param  body         The JSON body, empty when there is none.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Answer(int status, String cacheControl, String body) {}
}
