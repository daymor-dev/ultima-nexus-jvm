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

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.daymor.ultimanexus.jvm.application.contract.account.EmailRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.LastSignInMethodException;
import dev.daymor.ultimanexus.jvm.application.contract.account.ProviderNotLinkedException;

import static org.assertj.core.api.Assertions.assertThat;

/** The advice answers the provider refusals under their codes, and covers the provider controller. */
class ReactiveProviderAdviceTest {

    @Test
    void shouldAnswerProviderTheAccountDoesNotHaveWithNotFound() {

        final ResponseEntity<Object> reply = new ReactiveAccountAdvice().refused(new ProviderNotLinkedException());

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(String.valueOf(reply.getBody())).contains(ProviderNotLinkedException.CODE);
    }

    @Test
    void shouldAnswerLastWayToSignInWithConflict() {

        final ResponseEntity<Object> reply = new ReactiveAccountAdvice().refused(new LastSignInMethodException());

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(String.valueOf(reply.getBody())).contains(LastSignInMethodException.CODE);
    }

    @Test
    void shouldAnswerEmaillessAccountWithConflictUnderItsCode() {

        final ResponseEntity<Object> reply = new ReactiveAccountAdvice().refused(new EmailRequiredException());

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(String.valueOf(reply.getBody())).contains(EmailRequiredException.CODE);
    }

    @Test
    void shouldApplyToTheProviderController() {

        assertThat(ReactiveAccountAdvice.class.getAnnotation(RestControllerAdvice.class).assignableTypes())
            .contains(ReactiveProviderController.class);
    }

    @Test
    void shouldHandleBothProviderRefusals() throws NoSuchMethodException {

        assertThat(ReactiveAccountAdvice.class.getMethod("refused", RuntimeException.class)
            .getAnnotation(ExceptionHandler.class)
            .value())
            .contains(ProviderNotLinkedException.class, LastSignInMethodException.class, EmailRequiredException.class);
    }
}
