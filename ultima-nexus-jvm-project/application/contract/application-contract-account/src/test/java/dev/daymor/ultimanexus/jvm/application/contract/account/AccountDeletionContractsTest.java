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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The refusals and the default behaviour of the account deletion hooks. */
class AccountDeletionContractsTest {

    /** The stable code of a refusal. */
    private static final String CODE = "last_administrator";

    /** What the refused caller is told. */
    private static final String MESSAGE = "The last administrator cannot be deleted.";

    private static Account account() {

        return new Account(UUID.randomUUID(), "malcolm", null, AccountStatus.ACTIVE, null, Set.of("ADMIN"), null);
    }

    @Test
    void shouldCarryTheStableCodeAndTheMessageOfTheRefusal() {

        final AccountDeletionRefusedException refusal = new AccountDeletionRefusedException(CODE, MESSAGE);

        assertThat(refusal.getCode()).isEqualTo(CODE);
        assertThat(refusal.getMessage()).isEqualTo(MESSAGE);
    }

    @Test
    void shouldRefuseBlankCodeOrMessage() {

        assertThatThrownBy(() -> new AccountDeletionRefusedException(" ", MESSAGE))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AccountDeletionRefusedException(CODE, ""))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldKeepStoreFailureOfBusyDeletionOutOfTheMessage() {

        final IllegalStateException cause = new IllegalStateException("canceling statement due to lock timeout");
        final AccountDeletionBusyException busy = new AccountDeletionBusyException(cause);

        assertThat(busy.getCode()).isEqualTo(AccountDeletionBusyException.CODE);
        assertThat(busy.getMessage()).doesNotContain("lock timeout");
        assertThat(busy.getCause()).isSameAs(cause);
    }

    @Test
    void shouldObjectToNothingAndFinishNothingByDefault() {

        final AccountDeletionListener listener = new AccountDeletionListener() {};
        final RecordingSubscriber before = new RecordingSubscriber(true);
        final RecordingSubscriber after = new RecordingSubscriber(true);

        listener.beforeDelete(account()).subscribe(before);
        listener.afterDelete(account()).subscribe(after);

        assertThat(before.signals()).containsExactly(RecordingSubscriber.SUBSCRIBE, RecordingSubscriber.COMPLETE);
        assertThat(after.signals()).containsExactly(RecordingSubscriber.SUBSCRIBE, RecordingSubscriber.COMPLETE);
    }
}
