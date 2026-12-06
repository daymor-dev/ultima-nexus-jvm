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
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRequests;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.StepUp;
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
 * Tests the servlet routes that act on the sessions of a signed-in caller, and the advice that answers the
 * refusals of every account route.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcStepUpControllerTest {

    /** The minutes of the step-up window. */
    private static final long WINDOW_MINUTES = 5;

    /** The families, mocked. */
    private final RefreshFamilies families = mock(RefreshFamilies.class);

    /** The step-up, mocked. */
    private final StepUp stepUp = mock(StepUp.class);

    /** The controller under test. */
    private final MvcStepUpController stepUps
        = new MvcStepUpController(families, stepUp, Callers.COOKIES, AccountSettings.defaults(), Callers.CALL_TIMEOUT);

    @Test
    void shouldEndEverySessionOfTheCaller() {

        final UUID account = UUID.randomUUID();
        given(families.endAll(account)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply = stepUps.signOutAll(null, Callers.tokenOf(account));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.NO_CONTENT.value());
        then(families).should().endAll(account);
    }

    @Test
    void shouldRefuseCrossSiteSignOutEverywhereWithoutTouchingTheService() {

        final ResponseEntity<Object> reply = stepUps.signOutAll("cross-site", Callers.tokenOf(UUID.randomUUID()));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.FORBIDDEN.value());
        then(families).should(never()).endAll(any());
    }

    @Test
    void shouldRefuseWhenNoAccessTokenIsPresent() {

        assertThatThrownBy(() -> stepUps.signOutAll(null, null)).isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldReauthenticateWithTheSessionOfTheTokenAndGiveBrowserTheAccessCookie() {

        final UUID account = UUID.randomUUID();
        final Jwt jwt = Callers.tokenOf(account);
        final UUID session = UUID.fromString(jwt.getClaimAsString(Callers.SESSION_CLAIM));
        given(stepUp.reauthenticate(account, session, Callers.PASSWORD))
            .willReturn(ReactorFlow.toFlow(Mono.just("fresh")));

        final ResponseEntity<Object> reply
            = stepUps.reauthenticate(Callers.SAME_ORIGIN, jwt, new AccountRequests.Password(Callers.PASSWORD));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.OK.value());
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(1)
            .allMatch(cookie -> cookie.startsWith("__Secure-access_token=fresh"));
    }

    @Test
    void shouldNotReauthenticateTokenThatNamesNoSession() {

        final Jwt withoutSession = Callers.tokenWithoutSession(UUID.randomUUID());

        assertThatThrownBy(
            () -> stepUps.reauthenticate(null, withoutSession, new AccountRequests.Password(Callers.PASSWORD)))
            .isInstanceOf(SignInRefusedException.class);
        then(stepUp).should(never()).reauthenticate(any(), any(), any());
    }

    @Test
    void shouldNotWaitLongerThanTheBoundForServiceThatNeverAnswers() {

        given(families.endAll(any())).willReturn(ReactorFlow.toFlow(Mono.never()));

        assertThatThrownBy(() -> stepUps.signOutAll(null, Callers.tokenOf(UUID.randomUUID())))
            .isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldAnswerAdviceRefusalsWithProblemJsonAndTheChallenge() {

        final ResponseEntity<Object> reply
            = new MvcAccountAdvice().refused(new StepUpRequiredException(Duration.ofMinutes(WINDOW_MINUTES)));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(reply.getHeaders().getContentType()).hasToString("application/problem+json");
        assertThat(reply.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE))
            .contains("insufficient_user_authentication");
    }

    @Test
    void shouldAnswerTimedOutCallWith503ThatNamesNeitherRouteNorRequest() {

        final ResponseEntity<Object> reply = new MvcAccountAdvice()
            .unavailable(new CallBlockingException("Gave up waiting for /sign-in", "/sign-in", Callers.CALL_TIMEOUT));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(String.valueOf(reply.getBody())).doesNotContain("sign-in");
        assertThat(reply.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    }
}
