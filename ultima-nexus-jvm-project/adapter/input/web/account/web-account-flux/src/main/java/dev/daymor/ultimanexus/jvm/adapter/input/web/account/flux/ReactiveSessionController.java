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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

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
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SignInService;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The routes that open, renew and end one session.
 *
 * <p>
 * A browser (a call carrying {@code Sec-Fetch-Site: same-origin}) keeps its refresh token only in an
 * {@code HttpOnly} cookie and never reads it in a body; any other browser call is refused. A native client sends and
 * receives the refresh token in the body. Every refusal of a sign-in or a refresh is the same {@code 401}.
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
public class ReactiveSessionController {

    /** Signs in. */
    private final SignInService signInService;

    /** Renews and ends sessions. */
    private final RefreshFamilies families;

    /** Builds a browser's cookies. */
    private final AuthCookies cookies;

    /** Names the refresh cookie. */
    private final AccountWebSettings settings;

    /**
     * Creates the controller.
     *
     * @param signInService signs in.
     * @param families      renews and ends sessions.
     * @param cookies       builds a browser's cookies.
     * @param settings      names the refresh cookie.
     */
    public ReactiveSessionController(
        final SignInService signInService, final RefreshFamilies families, final AuthCookies cookies,
        final AccountWebSettings settings) {

        this.signInService = Objects.requireNonNull(signInService, "signInService");
        this.families = Objects.requireNonNull(families, "families");
        this.cookies = Objects.requireNonNull(cookies, "cookies");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Signs in with a username and password.
     *
     * @param  site the fetch-metadata header of the call.
     * @param  body the credentials.
     * @return      the token pair, or a refusal.
     */
    @PostMapping(AccountRoutes.SIGN_IN)
    public Mono<ResponseEntity<Object>> authenticate(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        @RequestBody final AccountRequests.SignIn body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Mono.just(Replies.crossSite());
        }
        return Mono
            .fromSupplier(() -> new SignInRequest(Fields.text(body.username(), "username", Fields.NAME),
                Fields.text(body.password(), "password", Fields.PASSWORD)))
            .flatMap(request -> ReactorFlow.toMono(signInService.signIn(request)))
            .map(pair -> Replies.tokens(pair, carrier, cookies));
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
    public Mono<ResponseEntity<Object>> refresh(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        final ServerHttpRequest request, @RequestBody(required = false) final AccountRequests.@Nullable Refresh body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Mono.just(Replies.crossSite());
        }
        return Mono.fromSupplier(() -> presented(carrier, request, body).orElseThrow(RefreshRefusedException::new))
            .flatMap(token -> ReactorFlow.toMono(families.refresh(token)))
            .map(pair -> Replies.tokens(pair, carrier, cookies))
            .onErrorResume(RefreshRefusedException.class, refused -> Mono
                .just(Replies.problem(AccountProblems.of(refused).orElseThrow(), Replies.cleared(carrier, cookies))));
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
    public Mono<ResponseEntity<Object>> signOut(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        final ServerHttpRequest request, @RequestBody(required = false) final AccountRequests.@Nullable Refresh body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Mono.just(Replies.crossSite());
        }
        return Mono.justOrEmpty(presented(carrier, request, body))
            .flatMap(token -> ReactorFlow.toMono(families.end(token)))
            .then(Mono.fromSupplier(() -> Replies.noContent(Replies.cleared(carrier, cookies))));
    }

    private Optional<String> presented(
        final Carrier carrier, final ServerHttpRequest request, final AccountRequests.@Nullable Refresh body) {

        String value = null;

        if (carrier == Carrier.BROWSER_COOKIE) {

            final HttpCookie cookie = request.getCookies().getFirst(settings.refreshCookieName());

            if (cookie != null) {

                value = cookie.getValue();
            }
        } else if (body != null) {

            value = body.refreshToken();
        }
        return Optional.ofNullable(value).filter(token -> !token.isBlank());
    }
}
