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

import java.util.concurrent.Flow;

/**
 * Lets an application take part in the deletion of an account: refuse it beforehand, or finish it afterwards.
 *
 * <p>
 * Both methods run inside the deletion's transaction, which also holds the account row locked and the lock that
 * serializes deletions. A refusal from {@link #beforeDelete} therefore leaves nothing changed and nobody signed out,
 * and the guard sees the committed result of every deletion before it, so two administrators deleted at the same
 * moment cannot both be told that the other remains. A failure in {@link #afterDelete} rolls back everything the
 * deletion did.
 * </p>
 *
 * <p>
 * A blocking application builds its listener with {@link AccountDeletionListeners#blocking}; a reactive one
 * implements this interface and returns its own publishers.
 * </p>
 *
 * <p>
 * Declare any number of beans; each is consulted in bean order. Fail {@link #beforeDelete} with an
 * {@link AccountDeletionRefusedException} to refuse; the caller receives a {@code 409} under its code.
 * </p>
 *
 * {@snippet :
 *
 * class LastAdministratorGuard implements AccountDeletionListener {
 *
 *     @Override
 *     public Flow.Publisher<Void> beforeDelete(Account account) {
 *
 *         return administrators.isLast(account) ? refusal() : proceed();
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AccountErasure
 * @since  0.9.0
 */
public interface AccountDeletionListener {

    /**
     * Called before anything is changed; fail with {@link AccountDeletionRefusedException} to refuse the deletion.
     *
     * @param  account the account about to be deleted, read with its row locked.
     * @return         a publisher completing when the deletion may go ahead, or failing to refuse it.
     */
    default Flow.Publisher<Void> beforeDelete(final Account account) {

        return DeferredPublisher.nothing();
    }

    /**
     * Called after the account row was removed, in the same transaction; a failure here rolls the deletion back.
     *
     * @param  account the account that was deleted, as it was before.
     * @return         a publisher completing once the application's cleanup is done.
     */
    default Flow.Publisher<Void> afterDelete(final Account account) {

        return DeferredPublisher.nothing();
    }
}
