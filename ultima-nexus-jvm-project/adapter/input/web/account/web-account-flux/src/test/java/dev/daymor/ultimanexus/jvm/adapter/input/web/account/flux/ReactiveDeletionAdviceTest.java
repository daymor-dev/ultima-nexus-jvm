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

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionBusyException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;

import static org.assertj.core.api.Assertions.assertThat;

/** The reactive advice answers a deletion the application refused as a conflict under the guard's own code. */
class ReactiveDeletionAdviceTest {

    /** The stable code of the refusal. */
    private static final String CODE = "last_administrator";

    @Test
    void shouldAnswerDeletionRefusedByTheApplicationWithConflictUnderItsCode() {

        final ResponseEntity<Object> reply
            = new ReactiveAccountAdvice().refused(new AccountDeletionRefusedException(CODE, "Keep one administrator."));

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(String.valueOf(reply.getBody())).contains(CODE);
    }

    @Test
    void shouldHandleBothDeletionRefusals() throws NoSuchMethodException {

        assertThat(ReactiveAccountAdvice.class.getMethod("refused", RuntimeException.class)
            .getAnnotation(ExceptionHandler.class)
            .value()).contains(AccountDeletionRefusedException.class, AccountDeletionBusyException.class);
    }
}
