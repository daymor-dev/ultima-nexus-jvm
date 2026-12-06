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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountErasure;

/**
 * What the application contributes to a deletion: its erasures, its guards and after hooks, and the transaction.
 *
 * {@snippet :
 *
 * AccountDeletionParticipation participation
 *     = new AccountDeletionParticipation(List.of(erasure), List.of(guard), AccountTransaction.unmanaged());
 * }
 *
 * @param  erasures    the erasures, run in order; empty for an application that owns no rows.
 * @param  listeners   the guards and after hooks, consulted in order; empty for none.
 * @param  transaction the transaction around the whole deletion.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record AccountDeletionParticipation(
    List<AccountErasure> erasures, List<AccountDeletionListener> listeners, AccountTransaction transaction) {

    /**
     * Canonical constructor copying the lists.
     *
     * @param erasures    the erasures, run in order.
     * @param listeners   the guards and after hooks.
     * @param transaction the transaction around the whole deletion.
     */
    public AccountDeletionParticipation {

        erasures = List.copyOf(erasures);
        listeners = List.copyOf(listeners);
        Objects.requireNonNull(transaction, "transaction");
    }
}
