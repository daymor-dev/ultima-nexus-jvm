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

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the answers both stacks build: the refresh token reaches a browser as a cookie and never in a body, and a
 * refusal is a problem document that can also expire the cookies.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RepliesTest {

    /** The refresh token of the tests. */
    private static final String REFRESH_TOKEN = "refresh-secret-value";

    /** The seconds an access token lives in the tests. */
    private static final long LIFETIME = 900;

    /** The access token a step-up issues. */
    private static final String FRESH = "fresh-value";

    /** The minutes of the step-up window. */
    private static final long WINDOW_MINUTES = 5;

    /** The attribute of an expired cookie. */
    private static final String EXPIRED = "Max-Age=0";

    /** The pair of the tests. */
    private static final TokenResponse PAIR = new TokenResponse("access-value", REFRESH_TOKEN, LIFETIME);

    /** The cookie builder of the tests. */
    private final AuthCookies cookies = new AuthCookies(new AccountWebSettings("/api/auth", "__Secure-refresh_token",
        "__Secure-access_token", "/api", true, Duration.ofDays(30)));

    @Test
    void shouldPutRefreshTokenInBodyOfNativeClientAndSetNoCookie() {

        final ResponseEntity<Object> reply = Replies.tokens(PAIR, Carrier.BODY, cookies);

        assertThat(reply.getBody()).isInstanceOf(AccountResponses.NativeTokens.class);
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void shouldKeepRefreshTokenOutOfBodyOfBrowser() {

        final ResponseEntity<Object> reply = Replies.tokens(PAIR, Carrier.BROWSER_COOKIE, cookies);

        assertThat(String.valueOf(reply.getBody())).doesNotContain(REFRESH_TOKEN);
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).anyMatch(
            cookie -> cookie.startsWith("__Secure-refresh_token=" + REFRESH_TOKEN) && cookie.contains("HttpOnly"));
    }

    @Test
    void shouldExpireCookiesOnlyForBrowser() {

        assertThat(Replies.cleared(Carrier.BODY, cookies)).isEmpty();
        assertThat(Replies.cleared(Carrier.BROWSER_COOKIE, cookies)).hasSize(2)
            .allMatch(cookie -> cookie.toString().contains(EXPIRED));
    }

    @Test
    void shouldAnswerRefusalAsProblemWithItsChallengeAndCookiesToExpire() {

        final AccountProblem problem
            = AccountProblems.of(new StepUpRequiredException(Duration.ofMinutes(WINDOW_MINUTES))).orElseThrow();

        final ResponseEntity<Object> reply = Replies.problem(problem, cookies.cleared());

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(reply.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(reply.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE))
            .contains("insufficient_user_authentication");
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(2);
    }

    @Test
    void shouldAnswerNoContentAndAcceptedWithoutBodyOrCookie() {

        assertThat(Replies.noContent().getStatusCode().value()).isEqualTo(HttpStatus.NO_CONTENT.value());
        assertThat(Replies.noContent().getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
        assertThat(Replies.accepted().getStatusCode().value()).isEqualTo(HttpStatus.ACCEPTED.value());
        assertThat(Replies.accepted().getBody()).isNull();
        assertThat(Replies.noContent(List.of()).getBody()).isNull();
    }

    @Test
    void shouldAnswerAnUnavailableCallWith503AndNoCookie() {

        final ResponseEntity<Object> reply = Replies.problem(AccountProblems.unavailable(), List.of());

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void shouldGiveBrowserTheFreshAccessTokenAsCookieAndLeaveTheRefreshCookieAlone() {

        final ResponseEntity<Object> reply = Replies.reauthenticated(FRESH, LIFETIME, Carrier.BROWSER_COOKIE, cookies);

        assertThat(reply.getBody()).isEqualTo(new AccountResponses.Reauthenticated(FRESH, LIFETIME, "Bearer"));
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(1)
            .allMatch(cookie -> cookie.startsWith("__Secure-access_token=fresh-value"));
    }

    @Test
    void shouldGiveNativeClientTheFreshAccessTokenInTheBodyOnly() {

        final ResponseEntity<Object> reply = Replies.reauthenticated(FRESH, LIFETIME, Carrier.BODY, cookies);

        assertThat(reply.getBody()).isInstanceOf(AccountResponses.Reauthenticated.class);
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    }
}
