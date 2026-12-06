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
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegistrationClosedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests of the web contract the reactive and the servlet account controllers share: the cookie carriers (D11),
 * the browser decision (D11, D12), the problem mapping that reveals nothing (D4) and the field limits.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebContractTest {

    /** The mount path of the tests. */
    private static final String MOUNT = "/api/auth";

    /** The refresh cookie name of the tests. */
    private static final String REFRESH = "__Secure-refresh_token";

    /** The access cookie name of the tests. */
    private static final String ACCESS = "__Secure-access_token";

    /** The access token of the tests. */
    private static final String ACCESS_TOKEN = "access-value";

    /** The seconds an access token lives in the tests. */
    private static final long LIFETIME = 900;

    /** The days a refresh cookie lives in the tests. */
    private static final long DAYS = 30;

    /** The step-up window of the tests. */
    private static final Duration WINDOW = Duration.ofMinutes(5);

    /** The status of an unauthenticated call. */
    private static final int UNAUTHORIZED = 401;

    /** The status of a refused request. */
    private static final int BAD_REQUEST = 400;

    /** The status of a forbidden call. */
    private static final int FORBIDDEN = 403;

    /** The status of a call that could not be completed in time. */
    private static final int UNAVAILABLE = 503;

    /** The status of a conflict. */
    private static final int CONFLICT = 409;

    /** An {@code Accept-Language} header preferring Canadian French. */
    private static final String FRENCH = "fr-CA,fr;q=0.8";

    /** The length of a hostile header. */
    private static final int TOO_LONG_HEADER = 300;

    /** The API prefix of the tests. */
    private static final String API = "/api";

    /** The refresh token of the tests. */
    private static final String REFRESH_TOKEN = "refresh-value";

    /** The SameSite value. */
    private static final String STRICT = "Strict";

    /** The challenge header. */
    private static final String CHALLENGE = "WWW-Authenticate";

    /** A reason of the tests. */
    private static final String REASON = "Too short.";

    /** The name of a field in the tests. */
    private static final String USERNAME = "username";

    private static AccountWebSettings settings(final boolean secure, final String accessName) {

        return new AccountWebSettings(MOUNT, REFRESH, accessName, API, secure, Duration.ofDays(DAYS));
    }

    private static ResponseCookie named(final List<ResponseCookie> cookies, final String name) {

        return cookies.stream().filter(cookie -> cookie.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void shouldIssueRefreshCookieHttpOnlySecureStrictOnTheAccountRoutesOnly() {

        final List<ResponseCookie> cookies
            = new AuthCookies(settings(true, ACCESS)).issued(ACCESS_TOKEN, LIFETIME, REFRESH_TOKEN);
        final ResponseCookie refresh = named(cookies, REFRESH);

        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.isSecure()).isTrue();
        assertThat(refresh.getSameSite()).isEqualTo(STRICT);
        assertThat(refresh.getPath()).isEqualTo(MOUNT);
        assertThat(refresh.getMaxAge()).isEqualTo(Duration.ofDays(DAYS));
        assertThat(refresh.getValue()).isEqualTo(REFRESH_TOKEN);
    }

    @Test
    void shouldIssueAccessCookieOnTheApiPrefixWithTheAccessTokenLifetime() {

        final ResponseCookie access
            = named(new AuthCookies(settings(true, ACCESS)).issued(ACCESS_TOKEN, LIFETIME, REFRESH_TOKEN), ACCESS);

        assertThat(access.isHttpOnly()).isTrue();
        assertThat(access.isSecure()).isTrue();
        assertThat(access.getSameSite()).isEqualTo(STRICT);
        assertThat(access.getPath()).isEqualTo(API);
        assertThat(access.getMaxAge()).isEqualTo(Duration.ofSeconds(LIFETIME));
    }

    @Test
    void shouldIssueNoAccessCookieWhenNoNameIsConfigured() {

        final List<ResponseCookie> cookies
            = new AuthCookies(settings(true, null)).issued(ACCESS_TOKEN, LIFETIME, REFRESH_TOKEN);

        assertThat(cookies).extracting(ResponseCookie::getName).containsExactly(REFRESH);
    }

    @Test
    void shouldClearBothCookiesOnTheSamePathsTheyWereIssuedOn() {

        final List<ResponseCookie> cleared = new AuthCookies(settings(true, ACCESS)).cleared();

        assertThat(named(cleared, REFRESH).getMaxAge()).isEqualTo(Duration.ZERO);
        assertThat(named(cleared, REFRESH).getPath()).isEqualTo(MOUNT);
        assertThat(named(cleared, ACCESS).getMaxAge()).isEqualTo(Duration.ZERO);
        assertThat(named(cleared, ACCESS).getPath()).isEqualTo(API);
    }

    @Test
    void shouldRefuseSecurePrefixedCookieWithoutTheSecureAttribute() {

        assertThatIllegalArgumentException().isThrownBy(() -> settings(false, null));
    }

    @Test
    void shouldRefuseMountPathWithTrailingSlash() {

        assertThatIllegalArgumentException()
            .isThrownBy(() -> new AccountWebSettings("/api/auth/", "refresh", null, "/", true, Duration.ofDays(1)));
    }

    @Test
    void shouldTreatRequestWithoutFetchMetadataAsNativeClient() {

        assertThat(Carrier.of(null)).isEqualTo(Carrier.BODY);
        assertThat(Carrier.of(" ")).isEqualTo(Carrier.BODY);
    }

    @Test
    void shouldServeBrowserCallOnlyFromTheSameOrigin() {

        assertThat(Carrier.of("same-origin")).isEqualTo(Carrier.BROWSER_COOKIE);
        assertThat(Carrier.of("same-site")).isEqualTo(Carrier.REFUSED);
        assertThat(Carrier.of("cross-site")).isEqualTo(Carrier.REFUSED);
        assertThat(Carrier.of("none")).isEqualTo(Carrier.REFUSED);
    }

    @Test
    void shouldLeaveRefreshTokenOutOfTheBodyOfBrowsers() {

        final TokenResponse pair = new TokenResponse(ACCESS_TOKEN, REFRESH_TOKEN, LIFETIME);

        assertThat(AccountResponses.of(pair, Carrier.BROWSER_COOKIE)).isInstanceOf(AccountResponses.BrowserTokens.class)
            .hasToString("BrowserTokens[expiresInSeconds=900]");
        assertThat(AccountResponses.of(pair, Carrier.BODY)).isInstanceOf(AccountResponses.NativeTokens.class);
        assertThat(AccountResponses.BrowserTokens.class.getRecordComponents()).extracting("name")
            .doesNotContain("refreshToken");
    }

    @Test
    void shouldAnswerEverySignInAndRefreshRefusalWithTheSameStatus() {

        final AccountProblem signIn = AccountProblems.of(new SignInRefusedException()).orElseThrow();
        final AccountProblem refresh = AccountProblems.of(new RefreshRefusedException()).orElseThrow();

        assertThat(signIn.status()).isEqualTo(UNAUTHORIZED);
        assertThat(refresh.status()).isEqualTo(UNAUTHORIZED);
        assertThat(signIn.headers().getFirst(CHALLENGE)).isEqualTo("Bearer");
        assertThat(signIn.body().getDetail()).doesNotContain("locked", "unknown", "disabled", "unconfirmed");
    }

    @Test
    void shouldChallengeStaleSignInWithRfc9470() {

        final AccountProblem problem = AccountProblems.of(new StepUpRequiredException(WINDOW)).orElseThrow();

        assertThat(problem.status()).isEqualTo(UNAUTHORIZED);
        assertThat(problem.headers().getFirst(CHALLENGE))
            .isEqualTo("Bearer error=\"insufficient_user_authentication\", max_age=" + WINDOW.toSeconds());
    }

    @Test
    void shouldMapTheOtherRefusalsToTheirStatus() {

        assertThat(AccountProblems.of(new OneTimeTokenRefusedException()).orElseThrow().status())
            .isEqualTo(BAD_REQUEST);
        assertThat(AccountProblems.of(new RegistrationClosedException()).orElseThrow().status()).isEqualTo(FORBIDDEN);
        assertThat(AccountProblems.of(new AccountConflictException()).orElseThrow().status()).isEqualTo(CONFLICT);
        assertThat(AccountProblems.crossSite().status()).isEqualTo(FORBIDDEN);
    }

    @Test
    void shouldAnswerTimedOutCallWithServiceUnavailableThatSaysNothingAboutTheRequest() {

        final AccountProblem problem = AccountProblems.unavailable();

        assertThat(problem.status()).isEqualTo(UNAVAILABLE);
        assertThat(problem.body().getTitle()).isEqualTo("service_unavailable");
        assertThat(problem.challenge()).isNull();
        assertThat(problem.reasons()).isEmpty();
    }

    @Test
    void shouldListTheReasonsOfAnInvalidRequest() {

        final AccountProblem problem
            = AccountProblems.of(new InvalidAccountRequestException(List.of(REASON))).orElseThrow();

        assertThat(problem.status()).isEqualTo(BAD_REQUEST);
        assertThat(problem.body().getProperties()).containsEntry(AccountProblem.REASONS, List.of(REASON));
    }

    @Test
    void shouldLeaveUnknownFailuresToTheGeneralErrorHandling() {

        assertThat(AccountProblems.of(new IllegalStateException("boom"))).isEmpty();
    }

    @Test
    void shouldRefuseMissingOrOverLongField() {

        assertThatThrownBy(() -> Fields.text(null, USERNAME, Fields.NAME))
            .isInstanceOf(InvalidAccountRequestException.class)
            .hasMessageContaining(USERNAME);
        assertThatThrownBy(() -> Fields.text("x".repeat(Fields.NAME + 1), USERNAME, Fields.NAME))
            .isInstanceOf(InvalidAccountRequestException.class);
        assertThat(Fields.optional("", "password", Fields.PASSWORD)).isNull();
        assertThat(Fields.text("m", USERNAME, Fields.NAME)).isEqualTo("m");
    }

    @Test
    void shouldNeverPrintSecretsOfBodies() {

        assertThat(new AccountRequests.SignIn("malcolm", "hunter2")).hasToString("SignIn[username=malcolm]");
        assertThat(new AccountRequests.ChangePassword("old-secret", "code-secret", "new-secret"))
            .hasToString("ChangePassword[]");
    }

    @Test
    void shouldPickTheMostPreferredLanguageAndIgnoreHostileHeaders() {

        assertThat(AcceptedLocales.first(FRENCH, Locale.ENGLISH)).isEqualTo(Locale.CANADA_FRENCH);
        assertThat(AcceptedLocales.orEnglish(FRENCH)).isEqualTo(Locale.CANADA_FRENCH);
        assertThat(AcceptedLocales.orEnglish(null)).isEqualTo(Locale.ENGLISH);
        assertThat(AcceptedLocales.first("*", Locale.ENGLISH)).isEqualTo(Locale.ENGLISH);
        assertThat(AcceptedLocales.first(null, Locale.JAPANESE)).isEqualTo(Locale.JAPANESE);
        assertThat(AcceptedLocales.first(";;;;q=x,,", Locale.ENGLISH)).isEqualTo(Locale.ENGLISH);
        assertThat(AcceptedLocales.first("a".repeat(TOO_LONG_HEADER), Locale.ENGLISH)).isEqualTo(Locale.ENGLISH);
    }
}
