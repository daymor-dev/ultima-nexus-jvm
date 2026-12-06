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

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRequests;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountResponses;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountWebSettings;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AuthCookies;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegisterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletion;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountProfiles;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountRegistration;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FirstPassword;
import dev.daymor.ultimanexus.jvm.infrastructure.account.IdentifierChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordRecovery;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SignInService;
import dev.daymor.ultimanexus.jvm.infrastructure.account.StepUp;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests of the reactive account controllers over mocked services: the carrier decision (D11), the cross-site
 * refusal (D12), the refusals that reveal nothing (D4) and the routing of each route to its service.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveControllersTest {

    /** The refresh cookie name. */
    private static final String REFRESH_COOKIE = "__Secure-refresh_token";

    /** The mount path. */
    private static final String MOUNT = "/api/auth";

    /** The value of a call from the page's own origin. */
    private static final String SAME_ORIGIN = "same-origin";

    /** The username of the tests. */
    private static final String NAME = "malcolm";

    /** The address of the tests. */
    private static final String EMAIL = "m@example.org";

    /** An address nobody holds. */
    private static final String STRANGER = "nobody@example.org";

    /** A body token a browser call must ignore. */
    private static final String IGNORED = "ignored";

    /** The attribute of an expired cookie. */
    private static final String EXPIRED = "Max-Age=0";

    /** The wait for a result. */
    private static final Duration WAIT = Duration.ofSeconds(5);

    /** The minutes of the step-up window. */
    private static final long WINDOW_MINUTES = 5;

    /** The refresh token the tests issue. */
    private static final String REFRESH_TOKEN = "refresh-secret-value";

    /** The seconds an access token lives. */
    private static final long LIFETIME = 900;

    /** The pair the services issue. */
    private static final TokenResponse PAIR = new TokenResponse("access-value", REFRESH_TOKEN, LIFETIME);

    /** The services, mocked. */
    private final SignInService signIn = mock(SignInService.class);

    /** The families, mocked. */
    private final RefreshFamilies families = mock(RefreshFamilies.class);

    /** The step-up, mocked. */
    private final StepUp stepUp = mock(StepUp.class);

    /** The registration, mocked. */
    private final AccountRegistration registration = mock(AccountRegistration.class);

    /** The recovery, mocked. */
    private final PasswordRecovery recovery = mock(PasswordRecovery.class);

    /** The identifier changes, mocked. */
    private final IdentifierChanges identifiers = mock(IdentifierChanges.class);

    /** The password changes, mocked. */
    private final PasswordChanges passwordChanges = mock(PasswordChanges.class);

    /** The deletion, mocked. */
    private final AccountDeletion deletion = mock(AccountDeletion.class);

    /** The settings. */
    private final AccountWebSettings settings
        = new AccountWebSettings(MOUNT, REFRESH_COOKIE, "__Secure-access_token", "/api", true, Duration.ofDays(30));

    /** The cookie builder. */
    private final AuthCookies cookies = new AuthCookies(settings);

    /** The session controller. */
    private final ReactiveSessionController sessions
        = new ReactiveSessionController(signIn, families, cookies, settings);

    /** The step-up controller. */
    private final ReactiveStepUpController stepUps
        = new ReactiveStepUpController(families, stepUp, cookies, AccountSettings.defaults());

    /** The registration controller. */
    private final ReactiveRegistrationController registrations
        = new ReactiveRegistrationController(registration, recovery, identifiers);

    /** The account controller. */
    private final ReactiveAccountController accounts = new ReactiveAccountController(mock(AccountProfiles.class),
        deletion, passwordChanges, mock(FirstPassword.class), identifiers, cookies);

    private static Jwt tokenOf(final UUID account) {

        return Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .subject(account.toString())
            .claim("sid", UUID.randomUUID().toString())
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(LIFETIME))
            .build();
    }

    private static MockServerHttpRequest.BodyBuilder post() {

        return MockServerHttpRequest.post(MOUNT + "/refresh");
    }

    @Test
    void shouldGiveNativeClientBothTokensInTheBodyAndNoCookie() {

        given(signIn.signIn(new SignInRequest(NAME, "pw"))).willReturn(ReactorFlow.toFlow(Mono.just(PAIR)));

        final ResponseEntity<Object> reply
            = sessions.authenticate(null, new AccountRequests.SignIn(NAME, "pw")).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.OK.value());
        assertThat(reply.getBody()).isInstanceOf(AccountResponses.NativeTokens.class);
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void shouldGiveBrowserTheRefreshTokenOnlyAsHttpOnlyCookie() {

        given(signIn.signIn(any())).willReturn(ReactorFlow.toFlow(Mono.just(PAIR)));

        final ResponseEntity<Object> reply
            = sessions.authenticate(SAME_ORIGIN, new AccountRequests.SignIn(NAME, "pw")).block(WAIT);

        assertThat(reply.getBody()).isInstanceOf(AccountResponses.BrowserTokens.class);
        assertThat(String.valueOf(reply.getBody())).doesNotContain(REFRESH_TOKEN);
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE))
            .anyMatch(cookie -> cookie.startsWith(REFRESH_COOKIE + "=" + REFRESH_TOKEN)
                && cookie.contains("HttpOnly")
                && cookie.contains("Secure")
                && cookie.contains("SameSite=Strict")
                && cookie.contains("Path=" + MOUNT));
    }

    @Test
    void shouldRefuseCrossSiteBrowserSignInWithoutTouchingTheService() {

        final ResponseEntity<Object> reply
            = sessions.authenticate("cross-site", new AccountRequests.SignIn(NAME, "pw")).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.FORBIDDEN.value());
        then(signIn).should(never()).signIn(any());
    }

    @Test
    void shouldRefuseSiblingSubdomainBrowserRefresh() {

        final ResponseEntity<Object> reply = sessions.refresh("same-site", post().build(), null).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.FORBIDDEN.value());
        then(families).should(never()).refresh(any());
    }

    @Test
    void shouldRefreshBrowserFromItsCookieAndIgnoreTheBody() {

        given(families.refresh(REFRESH_TOKEN)).willReturn(ReactorFlow.toFlow(Mono.just(PAIR)));

        final ResponseEntity<Object> reply
            = sessions
                .refresh(SAME_ORIGIN, post().cookie(new HttpCookie(REFRESH_COOKIE, REFRESH_TOKEN)).build(),
                    new AccountRequests.Refresh(IGNORED))
                .block(WAIT);

        assertThat(reply.getBody()).isInstanceOf(AccountResponses.BrowserTokens.class);
        then(families).should(never()).refresh(IGNORED);
    }

    @Test
    void shouldRefreshNativeClientFromTheBody() {

        given(families.refresh(REFRESH_TOKEN)).willReturn(ReactorFlow.toFlow(Mono.just(PAIR)));

        final ResponseEntity<Object> reply
            = sessions.refresh(null, post().build(), new AccountRequests.Refresh(REFRESH_TOKEN)).block(WAIT);

        assertThat(reply.getBody()).isInstanceOf(AccountResponses.NativeTokens.class);
    }

    @Test
    void shouldExpireTheCookiesWhenBrowserRefreshIsRefused() {

        given(families.refresh(REFRESH_TOKEN))
            .willReturn(ReactorFlow.toFlow(Mono.error(new RefreshRefusedException())));

        final ResponseEntity<Object> reply
            = sessions.refresh(SAME_ORIGIN, post().cookie(new HttpCookie(REFRESH_COOKIE, REFRESH_TOKEN)).build(), null)
                .block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(2)
            .allMatch(cookie -> cookie.contains(EXPIRED));
    }

    @Test
    void shouldRefuseBrowserRefreshWithoutRefreshCookie() {

        final ResponseEntity<Object> reply = sessions.refresh(SAME_ORIGIN, post().build(), null).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        then(families).should(never()).refresh(any());
    }

    @Test
    void shouldSignOutAndExpireBrowserCookiesWhateverTheTokenWas() {

        given(families.end(REFRESH_TOKEN)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply
            = sessions.signOut(SAME_ORIGIN, post().cookie(new HttpCookie(REFRESH_COOKIE, REFRESH_TOKEN)).build(), null)
                .block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.NO_CONTENT.value());
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).allMatch(cookie -> cookie.contains(EXPIRED));
        then(families).should().end(REFRESH_TOKEN);
    }

    @Test
    void shouldEndEverySessionOfTheCaller() {

        final UUID account = UUID.randomUUID();
        given(families.endAll(account)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply = stepUps.signOutAll(null, tokenOf(account)).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.NO_CONTENT.value());
        then(families).should().endAll(account);
    }

    @Test
    void shouldRefuseAnAuthenticatedRouteWhenNoAccessTokenIsPresent() {

        assertThatThrownBy(() -> stepUps.signOutAll(null, null).block(WAIT)).isInstanceOf(SignInRefusedException.class);
        assertThatThrownBy(() -> accounts.profile(null).block(WAIT)).isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldReadTheLanguageOfRegistrationFromTheHeader() {

        given(registration.register(any())).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply
            = registrations.register("fr-CA,fr;q=0.8", new AccountRequests.Register(NAME, EMAIL, "pw")).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.ACCEPTED.value());
        then(registration).should().register(new RegisterRequest(NAME, EMAIL, "pw", Locale.CANADA_FRENCH));
    }

    @Test
    void shouldAcceptForgottenPasswordWhateverTheServiceDoes() {

        given(recovery.forgot(eq(STRANGER), any())).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply
            = registrations.forgot(null, new AccountRequests.Email(STRANGER)).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.ACCEPTED.value());
    }

    @Test
    void shouldRefuseMissingFieldBeforeCallingTheService() {

        assertThatThrownBy(() -> registrations.verifyEmail(new AccountRequests.Code(null)).block(WAIT))
            .hasMessageContaining("code");
        then(registration).should(never()).verifyEmail(any());
    }

    @Test
    void shouldPassCodeThatDoesNotWorkThroughAsTheOneRefusal() {

        given(registration.verifyEmail("bad"))
            .willReturn(ReactorFlow.toFlow(Mono.error(new OneTimeTokenRefusedException())));

        assertThatThrownBy(() -> registrations.verifyEmail(new AccountRequests.Code("bad")).block(WAIT))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldDeleteWithTheClaimsOfTheTokenSoTheStepUpIsChecked() {

        final UUID account = UUID.randomUUID();
        final Jwt jwt = tokenOf(account);
        given(deletion.delete(account, jwt.getClaims(), null)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply = accounts.delete(null, jwt).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.NO_CONTENT.value());
    }

    @Test
    void shouldNotDeleteWhenTheSignInIsStale() {

        final UUID account = UUID.randomUUID();
        given(deletion.delete(any(), any(), any())).willReturn(
            ReactorFlow.toFlow(Mono.error(new StepUpRequiredException(Duration.ofMinutes(WINDOW_MINUTES)))));

        assertThatThrownBy(() -> accounts.delete(null, tokenOf(account)).block(WAIT))
            .isInstanceOf(StepUpRequiredException.class);
    }

    @Test
    void shouldAnswerAdviceRefusalsWithProblemJsonAndTheChallenge() {

        final ResponseEntity<Object> reply
            = new ReactiveAccountAdvice().refused(new StepUpRequiredException(Duration.ofMinutes(WINDOW_MINUTES)));

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(reply.getHeaders().getContentType().toString()).isEqualTo("application/problem+json");
        assertThat(reply.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE))
            .contains("insufficient_user_authentication");
    }
}
