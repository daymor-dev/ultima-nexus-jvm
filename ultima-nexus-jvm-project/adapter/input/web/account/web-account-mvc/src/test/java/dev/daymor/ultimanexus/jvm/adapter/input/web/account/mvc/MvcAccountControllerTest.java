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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletion;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountProfiles;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FirstPassword;
import dev.daymor.ultimanexus.jvm.infrastructure.account.IdentifierChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Tests the servlet routes of a signed-in person's own account: who the caller is comes only from the verified
 * token, a deletion carries the claims so the step-up is checked, and a cross-site browser call is refused.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcAccountControllerTest {

    /** The minutes of the step-up window. */
    private static final long WINDOW_MINUTES = 5;

    /** The profiles, mocked. */
    private final AccountProfiles profiles = mock(AccountProfiles.class);

    /** The deletion, mocked. */
    private final AccountDeletion deletion = mock(AccountDeletion.class);

    /** The controller under test. */
    private final MvcAccountController accounts
        = new MvcAccountController(profiles, deletion, mock(PasswordChanges.class), mock(FirstPassword.class),
            mock(IdentifierChanges.class), Callers.COOKIES, Callers.CALL_TIMEOUT);

    @Test
    void shouldRefuseWhenNoAccessTokenIsPresent() {

        assertThatThrownBy(() -> accounts.profile(null)).isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldRefuseProfileOfAccountThatIsNoLongerThere() {

        given(profiles.of(any())).willReturn(ReactorFlow.toFlow(Mono.empty()));

        assertThatThrownBy(() -> accounts.profile(Callers.tokenOf(UUID.randomUUID())))
            .isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldDeleteWithTheClaimsOfTheTokenSoTheStepUpIsChecked() {

        final UUID account = UUID.randomUUID();
        final Jwt jwt = Callers.tokenOf(account);
        given(deletion.delete(account, jwt.getClaims(), null)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply = accounts.delete(null, jwt);

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.NO_CONTENT.value());
    }

    @Test
    void shouldNotDeleteWhenTheSignInIsStale() {

        given(deletion.delete(any(), any(), any())).willReturn(
            ReactorFlow.toFlow(Mono.error(new StepUpRequiredException(Duration.ofMinutes(WINDOW_MINUTES)))));

        assertThatThrownBy(() -> accounts.delete(null, Callers.tokenOf(UUID.randomUUID())))
            .isInstanceOf(StepUpRequiredException.class);
    }

    @Test
    void shouldRefuseCrossSiteDeletionWithoutTouchingTheService() {

        final ResponseEntity<Object> reply = accounts.delete("cross-site", Callers.tokenOf(UUID.randomUUID()));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.FORBIDDEN.value());
        then(deletion).should(never()).delete(any(), any(), any());
    }
}
