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

import org.jspecify.annotations.Nullable;

/**
 * Where the module finds and keeps accounts: the hook an application implements over its own account entity.
 *
 * <p>
 * The module ships an implementation over its own {@code local_account} table. An application that must keep an
 * account entity other rows refer to implements this port over that entity instead and the module's table is
 * unused. A credential write is conditional ({@link #replacePasswordHash}), so it never overwrites a concurrent
 * edit of the same row.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Account> found = directory.findByUsername("malcolm");
 * }
 *
 * @author Malcolm Rozé
 * @see    Account
 * @since  0.9.0
 */
public interface AccountDirectory {

    /**
     * Finds an account by its identifier.
     *
     * @param  id the identifier.
     * @return    a publisher emitting the account, or completing empty when there is none.
     */
    Flow.Publisher<Account> findById(UUID id);

    /**
     * Finds an account by its username, ignoring letter case.
     *
     * @param  username the submitted username.
     * @return          a publisher emitting the account, or completing empty when there is none.
     */
    Flow.Publisher<Account> findByUsername(String username);

    /**
     * Finds an account by its address, ignoring letter case.
     *
     * @param  email the address.
     * @return       a publisher emitting the account, or completing empty when there is none.
     */
    Flow.Publisher<Account> findByEmail(String email);

    /**
     * Creates an account.
     *
     * @param  account the account to create.
     * @return         a publisher emitting the stored account, or failing with {@link AccountConflictException}
     *                 when the username or the address is taken.
     */
    Flow.Publisher<Account> create(NewAccount account);

    /**
     * Replaces the stored password hash when it is still the one the caller read.
     *
     * <p>
     * A conditional write: a rehash after sign-in must not undo a password change that landed in between.
     * </p>
     *
     * @param  id          the account.
     * @param  expected    the hash the caller read, or {@code null} for an account without a password.
     * @param  replacement the new hash.
     * @return             a publisher emitting {@code true} when the hash was replaced and {@code false} when the
     *                     stored one differed.
     */
    Flow.Publisher<Boolean> replacePasswordHash(UUID id, @Nullable String expected, String replacement);

    /**
     * Counts the accounts, for the bootstrap that runs only while there are none.
     *
     * @return a publisher emitting the number of accounts.
     */
    Flow.Publisher<Long> count();

    /**
     * Changes the username.
     *
     * @param  id       the account.
     * @param  username the new username.
     * @return          a publisher completing once changed, or failing with {@link AccountConflictException} when
     *                  another account has the name.
     */
    Flow.Publisher<Void> changeUsername(UUID id, String username);

    /**
     * Replaces the address and records when it was confirmed.
     *
     * @param  id         the account.
     * @param  email      the new address.
     * @param  verifiedAt when the address was confirmed.
     * @return            a publisher completing once changed, or failing with {@link AccountConflictException} when
     *                    another account has the address.
     */
    Flow.Publisher<Void> changeEmail(UUID id, String email, Instant verifiedAt);

    /**
     * Records that an address was confirmed and activates the account if it was waiting for that.
     *
     * <p>
     * Conditional on the address still being the one the code was sent to: an address changed in between is not
     * confirmed by a code sent to the old one. A disabled account stays disabled.
     * </p>
     *
     * @param  id         the account.
     * @param  email      the address the code was sent to.
     * @param  verifiedAt when it was confirmed.
     * @return            a publisher emitting {@code true} when the address was confirmed and {@code false} when the
     *                    account has another address or is gone.
     */
    Flow.Publisher<Boolean> verifyEmail(UUID id, String email, Instant verifiedAt);

    /**
     * Sets the password hash whatever it was, for a reset where the code proves who is asking.
     *
     * @param  id   the account.
     * @param  hash the new hash.
     * @return      a publisher emitting {@code true} when the hash was set and {@code false} when the account is
     *              gone.
     */
    Flow.Publisher<Boolean> overwritePasswordHash(UUID id, String hash);

    /**
     * Deletes the account and the rows the directory keeps for it.
     *
     * @param  id the account.
     * @return    a publisher emitting {@code true} when the account was deleted and {@code false} when it was
     *            already gone.
     */
    Flow.Publisher<Boolean> delete(UUID id);

    /**
     * Locks the account for its deletion and reads it, inside the transaction the deletion runs in.
     *
     * <p>
     * Two things hold until that transaction ends. The account row is locked, so no other write to it interleaves.
     * And every deletion takes one lock that all deletions share, so deletions run one after another and a guard
     * that counts the remaining administrators sees the result of the deletion before it: a lock on the account
     * alone would let two administrators each find the other still there. Waiting for the lock is bounded; a wait
     * that runs out fails with {@link AccountDeletionBusyException}. The statement must run in the caller's
     * transaction and fail when there is none, because a lock taken outside one is released at once.
     * </p>
     *
     * @param  id the account.
     * @return    a publisher emitting the account as it is now, or completing empty when it is already gone.
     */
    Flow.Publisher<Account> lockForDeletion(UUID id);

    /**
     * Counts the active accounts other than one that hold a role, as the deletion's transaction sees them.
     *
     * <p>
     * A guard that keeps one holder of a role calls it inside {@link #lockForDeletion}'s transaction, where deletions
     * run one after another, so the count already reflects every deletion before it.
     * </p>
     *
     * @param  role      the role.
     * @param  excluding the account about to be deleted.
     * @return           a publisher emitting how many other accounts with the status {@code ACTIVE} hold the role.
     */
    Flow.Publisher<Long> countActiveWithRole(String role, UUID excluding);
}
