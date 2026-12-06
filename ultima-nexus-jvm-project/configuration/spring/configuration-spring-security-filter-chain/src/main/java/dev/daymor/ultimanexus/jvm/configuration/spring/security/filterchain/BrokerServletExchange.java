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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCookie;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;

/**
 * The servlet side of reading broker requests and writing their answers,
 * shared by the broker's filters and its login handler.
 *
 * <p>
 * Every answer is marked {@code Cache-Control: no-store}: each one carries or
 * refuses a one-time code or a credential, and none may be kept by a cache or
 * replayed from one (RFC 6749 §5.1).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BrokerServletExchange {

    /** Forbids caching the answer. */
    private static final String NO_STORE = "no-store";

    /** The pre-HTTP/1.1 peer of {@link #NO_STORE}, which RFC 6749 §5.1 also asks for. */
    private static final String NO_CACHE = "no-cache";

    private BrokerServletExchange() {

        // Not instantiable
    }

    /**
     * The request's parameters, as the protocol reads them.
     *
     * @param  request The request.
     * @return         Its parameters.
     */
    static FederatedBrokerProtocol.Parameters parametersOf(final HttpServletRequest request) {

        return name -> {

            final String[] values = request.getParameterValues(name);

            if (values == null) {

                return List.of();
            }

            return List.of(values);
        };
    }

    /**
     * Whether the request carries a form body, as a redemption must.
     *
     * @param  request The request.
     * @return         {@code true} for {@code application/x-www-form-urlencoded}.
     */
    static boolean isForm(final HttpServletRequest request) {

        final String contentType = request.getContentType();

        if (contentType == null) {

            return false;
        }

        try {

            return MediaType.APPLICATION_FORM_URLENCODED.isCompatibleWith(MediaType.parseMediaType(contentType));
        } catch (final InvalidMediaTypeException malformed) {

            return false;
        }
    }

    /**
     * Removes the pending request from the browser's session and ends the
     * session.
     *
     * <p>
     * The session existed only to carry the round trip to the provider; once
     * it returns, nothing in it may outlive the callback — the browser that
     * went to the provider must hold no credential of this application.
     * </p>
     *
     * @param  request The provider's callback.
     * @return         The pending request, or {@code null} when the session
     *                 holds none.
     */
    static @Nullable FederatedBrokerRequest takePending(final HttpServletRequest request) {

        final HttpSession session = request.getSession(false);

        if (session == null) {

            return null;
        }
        final Object pending = session.getAttribute(FederatedBrokerRequest.SESSION_ATTRIBUTE);
        session.invalidate();

        if (pending instanceof final FederatedBrokerRequest kept) {

            return kept;
        }

        return null;
    }

    /**
     * Answers with a status and no body.
     *
     * @param response The response.
     * @param status   The status.
     */
    static void status(final HttpServletResponse response, final int status) {

        noStore(response);
        response.setStatus(status);
    }

    /**
     * Answers with a redirect.
     *
     * @param response The response.
     * @param location Where the browser is sent.
     */
    static void redirect(final HttpServletResponse response, final URI location) {

        noStore(response);
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader(HttpHeaders.LOCATION, location.toString());
    }

    /**
     * Answers with a JSON document.
     *
     * @param  response    The response.
     * @param  status      The status.
     * @param  json        The document.
     * @throws IOException When the body cannot be written.
     */
    static void json(final HttpServletResponse response, final int status, final String json) throws IOException {

        noStore(response);
        response.setStatus(status);
        response.setContentType(FederatedTokenResponse.CONTENT_TYPE);
        response.getOutputStream().write(json.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Answers a redemption with the credential: its cookies as
     * {@code Set-Cookie} headers, and the token response as the body.
     *
     * @param  response    The response.
     * @param  credential  The credential.
     * @throws IOException When the body cannot be written.
     */
    static void credential(final HttpServletResponse response, final FederatedCredential credential)
        throws IOException {

        for (final FederatedCookie cookie: credential.cookies()) {

            response.addHeader(HttpHeaders.SET_COOKIE, FederatedResponseCookies.of(cookie).toString());
        }
        json(response, HttpServletResponse.SC_OK, FederatedTokenResponse.of(credential));
    }

    /**
     * Forbids caching the answer.
     *
     * @param response The response.
     */
    private static void noStore(final HttpServletResponse response) {

        response.setHeader(HttpHeaders.CACHE_CONTROL, NO_STORE);
        response.setHeader(HttpHeaders.PRAGMA, NO_CACHE);
    }
}
