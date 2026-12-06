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
import java.net.HttpCookie;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;

/**
 * Plays a browser through a federated sign-in against the running application
 * and a {@link StubIdentityProvider}, one hop at a time.
 *
 * <p>
 * Every request asks for HTML, as a navigation does, and no redirect is
 * followed on its own: a test decides which hop to take next, so it can stop
 * at any point of the flow, alter what the provider sent back, or assert on
 * the redirect itself. Cookies the application sets are kept and sent back to
 * it — never to the provider — which is what carries the sign-in's state across
 * the round trip and, once signed in, the session.
 * </p>
 *
 * {@snippet :
 *
 * FederatedSignInBrowser browser = new FederatedSignInBrowser(port);
 *
 * browser.signInThrough("google");
 * BrowserResponse notes = browser.fetch("/api/notes");
 * }
 *
 * @author Malcolm Rozé
 * @see    StubIdentityProvider
 * @since  0.9.0
 */
public final class FederatedSignInBrowser {

    /** Where Spring Security starts a sign-in, followed by the registration id. */
    public static final String AUTHORIZATION_PATH = "/oauth2/authorization/";

    /** What a browser navigation asks for. */
    private static final String NAVIGATION_ACCEPT = "text/html,application/xhtml+xml";

    /** What a script asks for: anything but HTML. */
    private static final String SCRIPT_ACCEPT = "application/json, text/plain";

    /** Separates cookies in a {@code Cookie} header. */
    private static final String COOKIE_SEPARATOR = "; ";

    /** Speaks HTTP/1.1 to both the application and the provider. */
    private final RestClient client = LocalServerRestClients.builder().build();

    /** The application's base URL. */
    private final URI application;

    /** The cookies the application set, by name. */
    private final Map<String, String> cookies = new LinkedHashMap<>();

    /**
     * Creates a browser with no cookies for the application on a local port.
     *
     * @param port The port the application listens on.
     */
    public FederatedSignInBrowser(final int port) {

        this.application = URI.create("http://localhost:" + port);
    }

    /**
     * Navigates to a page, as a person typing its address would.
     *
     * {@snippet :
     *
     * BrowserResponse toSignIn = browser.navigate("/api/notes");
     * }
     *
     * @param  target A path on the application, or an absolute URL.
     * @return        The response, redirect unfollowed.
     */
    public BrowserResponse navigate(final String target) {

        return send(application.resolve(target), NAVIGATION_ACCEPT);
    }

    /**
     * Takes the redirect a response pointed to.
     *
     * {@snippet :
     *
     * BrowserResponse toProvider = browser.follow(browser.navigate("/oauth2/authorization/google"));
     * }
     *
     * @param  redirect A response that redirected.
     * @return          The response at the redirect target.
     */
    public BrowserResponse follow(final BrowserResponse redirect) {

        return send(redirect.redirectTarget(), NAVIGATION_ACCEPT);
    }

    /**
     * Starts a sign-in through a provider and answers where the provider
     * sends the browser back, without going there.
     *
     * <p>
     * The returned URL is the application's callback carrying the code and
     * state — or the error — exactly as the provider issued it, so a test can
     * deliver it untouched with {@link #navigate(String)} or tamper with it
     * first.
     * </p>
     *
     * {@snippet :
     *
     * URI back = browser.returnFromProvider("google");
     * }
     *
     * @param  registrationId The provider's registration id.
     * @return                The callback URL the provider redirected to.
     */
    public URI returnFromProvider(final String registrationId) {

        return follow(navigate(AUTHORIZATION_PATH + registrationId)).redirectTarget();
    }

    /**
     * Signs in through a provider: starts the flow, visits the provider, and
     * delivers its answer to the application's callback.
     *
     * {@snippet :
     *
     * BrowserResponse afterCallback = browser.signInThrough("google");
     * }
     *
     * @param  registrationId The provider's registration id.
     * @return                The application's answer to the callback.
     */
    public BrowserResponse signInThrough(final String registrationId) {

        return navigate(returnFromProvider(registrationId).toString());
    }

    /**
     * Calls the application as a script running in the signed-in page would:
     * with the browser's cookies, but asking for data rather than a page.
     *
     * {@snippet :
     *
     * BrowserResponse notes = browser.fetch("/api/notes");
     * }
     *
     * @param  path A path on the application.
     * @return      The response.
     */
    public BrowserResponse fetch(final String path) {

        return send(application.resolve(path), SCRIPT_ACCEPT);
    }

    /**
     * Sends a JSON {@code POST} as a script running in the signed-in page
     * would: with the browser's cookies, and with whatever headers the script
     * adds — the anti-forgery token, or a bearer token.
     *
     * <p>
     * Called on a browser holding the application's session cookie and given
     * no token, it is exactly what a forged request from another site looks
     * like to the application.
     * </p>
     *
     * {@snippet :
     *
     * BrowserResponse created = browser.submit("/api/notes", "{\"text\":\"Hello\"}", Map.of("X-CSRF-TOKEN", token));
     * }
     *
     * @param  path    A path on the application.
     * @param  json    The request body.
     * @param  headers Extra request headers, by name.
     * @return         The response.
     */
    public BrowserResponse submit(final String path, final String json, final Map<String, String> headers) {

        final URI target = application.resolve(path);

        return exchange(client.post()
            .uri(target)
            .header(HttpHeaders.ACCEPT, SCRIPT_ACCEPT)
            .contentType(MediaType.APPLICATION_JSON)
            .headers(extra -> headers.forEach(extra::set))
            .body(json), target);
    }

    /**
     * A URL with one query parameter replaced, the way a tampered or replayed
     * redirect arrives.
     *
     * {@snippet :
     *
     * URI forged = FederatedSignInBrowser.replacingParameter(browser.returnFromProvider("google"), "state", "forged");
     * }
     *
     * @param  url   The URL.
     * @param  name  The parameter to replace, or add when absent.
     * @param  value Its new value.
     * @return       The URL carrying the new value.
     */
    public static URI replacingParameter(final URI url, final String name, final String value) {

        final Map<String, String> query = new LinkedHashMap<>(StubHttp.parameters(url.getRawQuery()));
        query.put(name, value);

        return URI.create(StubHttp.withParameters(withoutQuery(url), query));
    }

    /**
     * A URL with its query removed.
     *
     * @param  url The URL.
     * @return     Everything before its query.
     */
    private static String withoutQuery(final URI url) {

        final String address = url.toString();
        final int queryStart = address.indexOf('?');

        if (queryStart < 0) {

            return address;
        }

        return address.substring(0, queryStart);
    }

    /**
     * Sends one request, keeping the cookies the application sets.
     *
     * @param  target The absolute URL.
     * @param  accept What the request asks for.
     * @return        The response.
     */
    private BrowserResponse send(final URI target, final String accept) {

        return exchange(client.get().uri(target).header(HttpHeaders.ACCEPT, accept), target);
    }

    /**
     * Sends the request, with the application's cookies when it goes to the
     * application, and keeps the cookies the application sets.
     *
     * @param  request The request, ready but for its cookies.
     * @param  target  The absolute URL it goes to.
     * @return         The response.
     */
    private BrowserResponse exchange(final RestClient.RequestHeadersSpec<?> request, final URI target) {

        final boolean toApplication = Objects.equals(target.getAuthority(), application.getAuthority());

        return request.headers(headers -> {

            if (toApplication && !cookies.isEmpty()) {

                headers.set(HttpHeaders.COOKIE, cookieHeader());
            }
        }).exchangeForRequiredValue((sent, response) -> {

            if (toApplication) {

                response.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE).forEach(this::keep);
            }

            return read(target, response);
        });
    }

    /**
     * Records a response.
     *
     * @param  target      The URL requested.
     * @param  response    The response.
     * @return             The recorded response.
     * @throws IOException When the body cannot be read.
     */
    private static BrowserResponse read(final URI target, final ClientHttpResponse response) throws IOException {

        return new BrowserResponse(target, response.getStatusCode().value(), redirectOf(target, response),
            new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8));
    }

    /**
     * Where a response redirects, resolved against the URL requested.
     *
     * @param  target   The URL requested.
     * @param  response The response.
     * @return          The absolute redirect target, or {@code null} when the
     *                  response is not a redirect.
     */
    private static @Nullable URI redirectOf(final URI target, final ClientHttpResponse response) {

        final URI location = response.getHeaders().getLocation();

        if (location == null) {

            return null;
        }

        return target.resolve(location);
    }

    /**
     * Keeps, replaces or removes the cookies one {@code Set-Cookie} header
     * carries.
     *
     * @param setCookie The header's value.
     */
    private void keep(final String setCookie) {

        for (final HttpCookie cookie: HttpCookie.parse(setCookie)) {

            if (cookie.getMaxAge() == 0) {

                cookies.remove(cookie.getName());
            } else {

                cookies.put(cookie.getName(), cookie.getValue());
            }
        }
    }

    /**
     * The {@code Cookie} header carrying every kept cookie.
     *
     * @return The header value.
     */
    private String cookieHeader() {

        return cookies.entrySet()
            .stream()
            .map(cookie -> cookie.getKey() + "=" + cookie.getValue())
            .collect(Collectors.joining(COOKIE_SEPARATOR));
    }
}
