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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

/**
 * Builds the answers the account controllers share.
 *
 * {@snippet :
 *
 * ResponseEntity<Object> reply = Replies.tokens(pair, Carrier.BODY, cookies);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class Replies {

    private Replies() {

        // Not instantiable
    }

    /**
     * Answers with a token pair, in the body for a native client and in cookies for a browser.
     *
     * @param  pair    the issued pair.
     * @param  carrier how the caller keeps its tokens.
     * @param  cookies builds the browser's cookies.
     * @return         the {@code 200} answer.
     */
    public static
        ResponseEntity<Object> tokens(final TokenResponse pair, final Carrier carrier, final AuthCookies cookies) {

        final ResponseEntity.BodyBuilder reply = ResponseEntity.ok();

        if (carrier == Carrier.BROWSER_COOKIE) {

            reply
                .headers(withCookies(cookies.issued(pair.accessToken(), pair.expiresInSeconds(), pair.refreshToken())));
        }
        return reply.body(AccountResponses.of(pair, carrier));
    }

    /**
     * Answers a step-up: a fresh access token, in the body and, for a browser, in the access cookie.
     *
     * @param  token           the access token whose {@code auth_time} is now.
     * @param  lifetimeSeconds how long the access token lives.
     * @param  carrier         how the caller keeps its tokens.
     * @param  cookies         builds the browser's cookies.
     * @return                 the {@code 200} answer.
     */
    public static ResponseEntity<Object> reauthenticated(
        final String token, final long lifetimeSeconds, final Carrier carrier, final AuthCookies cookies) {

        final ResponseEntity.BodyBuilder reply = ResponseEntity.ok();

        if (carrier == Carrier.BROWSER_COOKIE) {

            reply.headers(withCookies(cookies.accessOnly(token, lifetimeSeconds)));
        }
        return reply.body(new AccountResponses.Reauthenticated(token, lifetimeSeconds, AccountResponses.BEARER));
    }

    /**
     * The cookies to expire for a caller: a browser's, none for a native client.
     *
     * @param  carrier how the caller keeps its tokens.
     * @param  cookies builds the browser's cookies.
     * @return         the cookies to expire.
     */
    public static List<ResponseCookie> cleared(final Carrier carrier, final AuthCookies cookies) {

        if (carrier == Carrier.BROWSER_COOKIE) {

            return cookies.cleared();
        }
        return List.of();
    }

    /**
     * Answers {@code 200} with a body.
     *
     * @param  body what to send.
     * @return      the answer.
     */
    public static ResponseEntity<Object> ok(final Object body) {

        return ResponseEntity.ok().body(body);
    }

    /**
     * Answers {@code 204}, clearing a browser's cookies when asked.
     *
     * @param  cleared the cookies to expire; empty for none.
     * @return         the answer.
     */
    public static ResponseEntity<Object> noContent(final List<ResponseCookie> cleared) {

        return ResponseEntity.noContent().headers(withCookies(cleared)).build();
    }

    /**
     * Answers {@code 204}, touching no cookie.
     *
     * @return the answer.
     */
    public static ResponseEntity<Object> noContent() {

        return noContent(List.of());
    }

    /**
     * Answers {@code 202}: the request was taken and says nothing about what it will do.
     *
     * @return the answer.
     */
    public static ResponseEntity<Object> accepted() {

        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }

    /**
     * Answers a refusal, expiring a browser's cookies when asked.
     *
     * @param  problem the answer to give.
     * @param  cleared the cookies to expire; empty for none.
     * @return         the problem answer.
     */
    public static ResponseEntity<Object> problem(final AccountProblem problem, final List<ResponseCookie> cleared) {

        final HttpHeaders headers = new HttpHeaders();
        headers.addAll(problem.headers());
        headers.addAll(withCookies(cleared));
        return ResponseEntity.status(problem.status())
            .headers(headers)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problem.body());
    }

    /**
     * Answers a browser call another origin caused.
     *
     * @return the {@code 403} problem answer.
     */
    public static ResponseEntity<Object> crossSite() {

        return problem(AccountProblems.crossSite(), List.of());
    }

    private static HttpHeaders withCookies(final List<ResponseCookie> cookies) {

        final HttpHeaders headers = new HttpHeaders();
        cookies.forEach(cookie -> headers.add(HttpHeaders.SET_COOKIE, cookie.toString()));
        return headers;
    }
}
