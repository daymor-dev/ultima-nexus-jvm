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

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionBusyException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A deletion the application refuses is a conflict under its own code; one that waited for its lock too long is 503.
 */
class DeletionProblemsTest {

    /** The stable code of the refusal. */
    private static final String CODE = "last_administrator";

    /** What the refused caller is told. */
    private static final String DETAIL = "Keep one administrator.";

    @Test
    void shouldAnswerDeletionTheApplicationRefusedWithConflictUnderItsOwnCode() {

        final AccountProblem problem
            = AccountProblems.of(new AccountDeletionRefusedException(CODE, DETAIL)).orElseThrow();

        assertThat(problem.status()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.body().getTitle()).isEqualTo(CODE);
        assertThat(problem.body().getDetail()).isEqualTo(DETAIL);
        assertThat(problem.challenge()).isNull();
    }

    @Test
    void shouldAnswerDeletionThatCouldNotGetItsLockWithServiceUnavailableAndNoStoreDetail() {

        final AccountProblem problem = AccountProblems
            .of(new AccountDeletionBusyException(new IllegalStateException("canceling statement due to lock timeout")))
            .orElseThrow();

        assertThat(problem.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(problem.body().getTitle()).isEqualTo(AccountDeletionBusyException.CODE);
        assertThat(problem.body().getDetail()).doesNotContain("lock timeout");
    }
}
