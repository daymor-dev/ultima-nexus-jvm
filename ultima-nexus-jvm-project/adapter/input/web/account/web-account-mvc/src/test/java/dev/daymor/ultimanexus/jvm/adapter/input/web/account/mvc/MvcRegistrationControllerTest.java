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

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRequests;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegisterRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountRegistration;
import dev.daymor.ultimanexus.jvm.infrastructure.account.IdentifierChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordRecovery;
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
 * Tests the public servlet routes of registration and recovery: the language of the mails, the one answer whatever
 * the service did, and the field checks that run before any service is called.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcRegistrationControllerTest {

    /** The username of the tests. */
    private static final String NAME = "malcolm";

    /** The address of the tests. */
    private static final String EMAIL = "m@example.org";

    /** A code that works. */
    private static final String GOOD = "good";

    /** A code of the tests. */
    private static final String CODE = "code";

    /** An address nobody holds. */
    private static final String STRANGER = "nobody@example.org";

    /** The registration, mocked. */
    private final AccountRegistration registration = mock(AccountRegistration.class);

    /** The recovery, mocked. */
    private final PasswordRecovery recovery = mock(PasswordRecovery.class);

    /** The controller under test. */
    private final MvcRegistrationController registrations
        = new MvcRegistrationController(registration, recovery, mock(IdentifierChanges.class), Callers.CALL_TIMEOUT);

    @Test
    void shouldReadTheLanguageOfRegistrationFromTheHeader() {

        given(registration.register(any())).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply
            = registrations.register("fr-CA,fr;q=0.8", new AccountRequests.Register(NAME, EMAIL, Callers.PASSWORD));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.ACCEPTED.value());
        then(registration).should().register(new RegisterRequest(NAME, EMAIL, Callers.PASSWORD, Locale.CANADA_FRENCH));
    }

    @Test
    void shouldWriteInEnglishWhenTheHeaderNamesNoLanguage() {

        given(registration.register(any())).willReturn(ReactorFlow.toFlow(Mono.empty()));

        registrations.register(null, new AccountRequests.Register(NAME, EMAIL, Callers.PASSWORD));

        then(registration).should().register(new RegisterRequest(NAME, EMAIL, Callers.PASSWORD, Locale.ENGLISH));
    }

    @Test
    void shouldAcceptForgottenPasswordWhateverTheServiceDoes() {

        given(recovery.forgot(eq(STRANGER), any())).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply = registrations.forgot(null, new AccountRequests.Email(STRANGER));

        assertThat(Callers.statusOf(reply)).isEqualTo(HttpStatus.ACCEPTED.value());
    }

    @Test
    void shouldRefuseMissingFieldBeforeCallingTheService() {

        assertThatThrownBy(() -> registrations.verifyEmail(new AccountRequests.Code(null))).hasMessageContaining(CODE);
        then(registration).should(never()).verifyEmail(any());
    }

    @Test
    void shouldPassCodeThatDoesNotWorkThroughAsTheOneRefusal() {

        given(registration.verifyEmail("bad"))
            .willReturn(ReactorFlow.toFlow(Mono.error(new OneTimeTokenRefusedException())));

        assertThatThrownBy(() -> registrations.verifyEmail(new AccountRequests.Code("bad")))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldAnswerNoContentWhenTheCodeWorks() {

        given(registration.verifyEmail(GOOD)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        assertThat(Callers.statusOf(registrations.verifyEmail(new AccountRequests.Code(GOOD))))
            .isEqualTo(HttpStatus.NO_CONTENT.value());
    }

    @Test
    void shouldResetThePasswordWithTheCodeAndAnswerNoContent() {

        given(recovery.reset(eq(CODE), eq(Callers.PASSWORD), any())).willReturn(ReactorFlow.toFlow(Mono.empty()));

        assertThat(Callers.statusOf(registrations.reset(null, new AccountRequests.Reset(CODE, Callers.PASSWORD))))
            .isEqualTo(HttpStatus.NO_CONTENT.value());
    }
}
