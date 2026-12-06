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

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRequests;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountResponses;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SignInService;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Tests that the servlet session routes answer exactly as the reactive ones do: the carriers of a browser and of a
 * native client, the cross-site refusal before anything is read, the one refusal for every sign-in failure, and a
 * bounded wait.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcSessionControllerTest {

    /** The username of the tests. */
    private static final String NAME = "malcolm";

    /** A body token a browser call must ignore. */
    private static final String IGNORED = "ignored";

    /** The sign-in, mocked. */
    private final SignInService signIn = mock(SignInService.class);

    /** The families, mocked. */
    private final RefreshFamilies families = mock(RefreshFamilies.class);

    /** The controller under test. */
    private final MvcSessionController sessions
        = new MvcSessionController(signIn, families, Callers.COOKIES, Callers.SETTINGS, Callers.CALL_TIMEOUT);

    private static MockHttpServletRequest request() {

        return new MockHttpServletRequest("POST", Callers.MOUNT + "/refresh");
    }

    private static MockHttpServletRequest withRefreshCookie(final String value) {

        final MockHttpServletRequest request = request();
        request.setCookies(new Cookie(Callers.REFRESH_COOKIE, value));
        return request;
    }

    @Test
    void shouldGiveNativeClientBothTokensInTheBodyAndNoCookie() {

        given(signIn.signIn(new SignInRequest(NAME, Callers.PASSWORD)))
            .willReturn(ReactorFlow.toFlow(Mono.just(Callers.PAIR)));

        final ResponseEntity<Object> reply
            = sessions.authenticate(null, new AccountRequests.SignIn(NAME, Callers.PASSWORD));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.OK.value());
        assertThat(reply.getBody()).isInstanceOf(AccountResponses.NativeTokens.class);
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void shouldGiveBrowserTheRefreshTokenOnlyAsHttpOnlyCookie() {

        given(signIn.signIn(any())).willReturn(ReactorFlow.toFlow(Mono.just(Callers.PAIR)));

        final ResponseEntity<Object> reply
            = sessions.authenticate(Callers.SAME_ORIGIN, new AccountRequests.SignIn(NAME, Callers.PASSWORD));

        assertThat(reply.getBody()).isInstanceOf(AccountResponses.BrowserTokens.class);
        assertThat(String.valueOf(reply.getBody())).doesNotContain(Callers.REFRESH_TOKEN);
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE))
            .anyMatch(cookie -> cookie.startsWith(Callers.REFRESH_COOKIE + "=" + Callers.REFRESH_TOKEN)
                && cookie.contains("HttpOnly")
                && cookie.contains("Secure")
                && cookie.contains("SameSite=Strict")
                && cookie.contains("Path=" + Callers.MOUNT));
    }

    @Test
    void shouldRefuseCrossSiteBrowserSignInWithoutTouchingTheService() {

        final ResponseEntity<Object> reply
            = sessions.authenticate("cross-site", new AccountRequests.SignIn(NAME, Callers.PASSWORD));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.FORBIDDEN.value());
        then(signIn).should(never()).signIn(any());
    }

    @Test
    void shouldRefuseSiblingSubdomainBrowserRefresh() {

        final ResponseEntity<Object> reply = sessions.refresh("same-site", request(), null);

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.FORBIDDEN.value());
        then(families).should(never()).refresh(any());
    }

    @Test
    void shouldRefreshBrowserFromItsCookieAndIgnoreTheBody() {

        given(families.refresh(Callers.REFRESH_TOKEN)).willReturn(ReactorFlow.toFlow(Mono.just(Callers.PAIR)));

        final ResponseEntity<Object> reply = sessions.refresh(Callers.SAME_ORIGIN,
            withRefreshCookie(Callers.REFRESH_TOKEN), new AccountRequests.Refresh(IGNORED));

        assertThat(reply.getBody()).isInstanceOf(AccountResponses.BrowserTokens.class);
        then(families).should(never()).refresh(IGNORED);
    }

    @Test
    void shouldRefreshNativeClientFromTheBodyAndNeverFromCookie() {

        given(families.refresh(Callers.REFRESH_TOKEN)).willReturn(ReactorFlow.toFlow(Mono.just(Callers.PAIR)));

        final ResponseEntity<Object> reply
            = sessions.refresh(null, withRefreshCookie(IGNORED), new AccountRequests.Refresh(Callers.REFRESH_TOKEN));

        assertThat(reply.getBody()).isInstanceOf(AccountResponses.NativeTokens.class);
        then(families).should(never()).refresh(IGNORED);
    }

    @Test
    void shouldExpireTheCookiesWhenBrowserRefreshIsRefused() {

        given(families.refresh(Callers.REFRESH_TOKEN))
            .willReturn(ReactorFlow.toFlow(Mono.error(new RefreshRefusedException())));

        final ResponseEntity<Object> reply
            = sessions.refresh(Callers.SAME_ORIGIN, withRefreshCookie(Callers.REFRESH_TOKEN), null);

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(2)
            .allMatch(cookie -> cookie.contains(Callers.EXPIRED));
    }

    @Test
    void shouldRefuseBrowserRefreshWithoutRefreshCookie() {

        final ResponseEntity<Object> reply = sessions.refresh(Callers.SAME_ORIGIN, request(), null);

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        then(families).should(never()).refresh(any());
    }

    @Test
    void shouldRefuseBrowserRefreshWithBlankCookie() {

        final ResponseEntity<Object> reply = sessions.refresh(Callers.SAME_ORIGIN, withRefreshCookie(" "), null);

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        then(families).should(never()).refresh(any());
    }

    @Test
    void shouldSignOutAndExpireBrowserCookiesWhateverTheTokenWas() {

        given(families.end(Callers.REFRESH_TOKEN)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply
            = sessions.signOut(Callers.SAME_ORIGIN, withRefreshCookie(Callers.REFRESH_TOKEN), null);

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.NO_CONTENT.value());
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).allMatch(cookie -> cookie.contains(Callers.EXPIRED));
        then(families).should().end(Callers.REFRESH_TOKEN);
    }

    @Test
    void shouldSignOutWithoutAnyTokenAndStillExpireTheCookies() {

        final ResponseEntity<Object> reply = sessions.signOut(Callers.SAME_ORIGIN, request(), null);

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.NO_CONTENT.value());
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(2);
        then(families).should(never()).end(any());
    }

    @Test
    void shouldNotWaitLongerThanTheBoundForServiceThatNeverAnswers() {

        given(signIn.signIn(any())).willReturn(ReactorFlow.toFlow(Mono.never()));

        assertThatThrownBy(() -> sessions.authenticate(null, new AccountRequests.SignIn(NAME, Callers.PASSWORD)))
            .isInstanceOfSatisfying(CallBlockingException.class,
                timeout -> assertThat(timeout.limit()).isEqualTo(Callers.CALL_TIMEOUT));
    }
}
