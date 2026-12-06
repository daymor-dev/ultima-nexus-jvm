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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountProblems;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRequests;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountWebSettings;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AuthCookies;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Carrier;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Fields;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Replies;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SignInService;

/**
 * The routes that open, renew and end one session, on the servlet stack.
 *
 * <p>
 * A browser (a call carrying {@code Sec-Fetch-Site: same-origin}) keeps its refresh token only in an
 * {@code HttpOnly} cookie and never reads it in a body; any other browser call is refused. A native client sends and
 * receives the refresh token in the body. Every refusal of a sign-in or a refresh is the same {@code 401}. Each call
 * waits for its service on the request's thread for at most the configured bound.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/auth/sign-in {"username":"malcolm","password":"..."}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.account.web.path:/auth}")
public class MvcSessionController {

    /** Signs in. */
    private final SignInService signInService;

    /** Renews and ends sessions. */
    private final RefreshFamilies families;

    /** Builds a browser's cookies. */
    private final AuthCookies cookies;

    /** Names the refresh cookie. */
    private final AccountWebSettings settings;

    /** Waits for the services. */
    private final Blocking blocking;

    /**
     * Creates the controller.
     *
     * @param signInService signs in.
     * @param families      renews and ends sessions.
     * @param cookies       builds a browser's cookies.
     * @param settings      names the refresh cookie.
     * @param callTimeout   the longest a call waits for a service, positive.
     */
    public MvcSessionController(
        final SignInService signInService, final RefreshFamilies families, final AuthCookies cookies,
        final AccountWebSettings settings, final Duration callTimeout) {

        this.signInService = Objects.requireNonNull(signInService, "signInService");
        this.families = Objects.requireNonNull(families, "families");
        this.cookies = Objects.requireNonNull(cookies, "cookies");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.blocking = new Blocking(callTimeout);
    }

    /**
     * Signs in with a username and password.
     *
     * @param  site the fetch-metadata header of the call.
     * @param  body the credentials.
     * @return      the token pair, or a refusal.
     */
    @PostMapping(AccountRoutes.SIGN_IN)
    public ResponseEntity<Object> authenticate(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        @RequestBody final AccountRequests.SignIn body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Replies.crossSite();
        }

        final SignInRequest request = new SignInRequest(Fields.text(body.username(), "username", Fields.NAME),
            Fields.text(body.password(), "password", Fields.PASSWORD));
        final TokenResponse pair = blocking.one(AccountRoutes.SIGN_IN, signInService.signIn(request));

        return Replies.tokens(pair, carrier, cookies);
    }

    /**
     * Exchanges a refresh token for a new pair.
     *
     * @param  site    the fetch-metadata header of the call.
     * @param  request the request, for the refresh cookie.
     * @param  body    the refresh token of a native client; a browser sends none.
     * @return         the new pair, or a {@code 401} that also expires a browser's cookies.
     */
    @PostMapping(AccountRoutes.REFRESH)
    public ResponseEntity<Object> refresh(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        final HttpServletRequest request, @RequestBody(required = false) final AccountRequests.@Nullable Refresh body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Replies.crossSite();
        }

        try {

            final String token = presented(carrier, request, body).orElseThrow(RefreshRefusedException::new);
            final TokenResponse pair = blocking.one(AccountRoutes.REFRESH, families.refresh(token));

            return Replies.tokens(pair, carrier, cookies);
        } catch (final RefreshRefusedException refused) {

            return Replies.problem(AccountProblems.of(refused).orElseThrow(), Replies.cleared(carrier, cookies));
        }
    }

    /**
     * Ends the session of the presented refresh token, whether or not it was live.
     *
     * @param  site    the fetch-metadata header of the call.
     * @param  request the request, for the refresh cookie.
     * @param  body    the refresh token of a native client.
     * @return         {@code 204}, expiring a browser's cookies.
     */
    @PostMapping(AccountRoutes.SIGN_OUT)
    public ResponseEntity<Object> signOut(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        final HttpServletRequest request, @RequestBody(required = false) final AccountRequests.@Nullable Refresh body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Replies.crossSite();
        }
        presented(carrier, request, body)
            .ifPresent(token -> blocking.done(AccountRoutes.SIGN_OUT, families.end(token)));
        return Replies.noContent(Replies.cleared(carrier, cookies));
    }

    private Optional<String> presented(
        final Carrier carrier, final HttpServletRequest request, final AccountRequests.@Nullable Refresh body) {

        String value = null;

        if (carrier == Carrier.BROWSER_COOKIE) {

            value = cookieValue(request);
        } else if (body != null) {

            value = body.refreshToken();
        }
        return Optional.ofNullable(value).filter(token -> !token.isBlank());
    }

    private @Nullable String cookieValue(final HttpServletRequest request) {

        final Cookie[] sent = request.getCookies();

        if (sent != null) {

            for (final Cookie cookie: sent) {

                if (settings.refreshCookieName().equals(cookie.getName())) {

                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
