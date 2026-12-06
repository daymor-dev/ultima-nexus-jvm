/*
 * Copyright (C) 2025 daymor.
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

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Flow;

/**
 * Keeps the failure counter, the lock and the session generation of each account.
 *
 * <p>
 * The counter moves by one atomic statement, never by a read and a write: parallel guesses must all count.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Integer> failures = states.incrementFailures(accountId);
 * }
 *
 * @author Malcolm Rozé
 * @see    SignInState
 * @since  0.9.0
 */
public interface SignInStates {

    /**
     * Reads an account's state.
     *
     * @param  accountId the account.
     * @return           a publisher emitting the state, the initial one when nothing is stored.
     */
    Flow.Publisher<SignInState> current(UUID accountId);

    /**
     * Counts one failed password check.
     *
     * @param  accountId the account.
     * @return           a publisher emitting the number of consecutive failures including this one.
     */
    Flow.Publisher<Integer> incrementFailures(UUID accountId);

    /**
     * Locks the account until an instant.
     *
     * @param  accountId the account.
     * @param  until     when the lock ends.
     * @return           a publisher completing once the lock is stored.
     */
    Flow.Publisher<Void> lockUntil(UUID accountId, Instant until);

    /**
     * Clears the failure counter and the lock.
     *
     * @param  accountId the account.
     * @return           a publisher completing once the state is cleared.
     */
    Flow.Publisher<Void> clearFailures(UUID accountId);

    /**
     * Moves the session generation, so every access token issued so far stops matching, and clears the failure
     * counter and the lock.
     *
     * @param  accountId the account.
     * @return           a publisher emitting the new generation.
     */
    Flow.Publisher<Long> advanceVersion(UUID accountId);

    /**
     * Deletes the state of an account, for the deletion of the account.
     *
     * @param  accountId the account.
     * @return           a publisher completing once it is deleted.
     */
    Flow.Publisher<Void> deleteOf(UUID accountId);
}
