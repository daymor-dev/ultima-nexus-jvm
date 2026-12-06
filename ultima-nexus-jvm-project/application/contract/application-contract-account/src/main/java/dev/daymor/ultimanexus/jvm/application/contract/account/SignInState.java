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
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * The sign-in bookkeeping of one account: how many guesses failed, until when it is locked and which session
 * generation its access tokens must carry.
 *
 * {@snippet :
 *
 * SignInState fresh = SignInState.initial(accountId);
 *
 * boolean locked = fresh.isLockedAt(Instant.now());
 * }
 *
 * @param  accountId      the account.
 * @param  failedAttempts the consecutive failed password checks.
 * @param  lockedUntil    when the lock ends, or {@code null} when the account is not locked.
 * @param  tokenVersion   the session generation, the {@code ver} claim of the account's access tokens.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record SignInState(UUID accountId, int failedAttempts, @Nullable Instant lockedUntil, long tokenVersion) {

    /**
     * Canonical constructor enforcing the required account.
     *
     * @param accountId      the account.
     * @param failedAttempts the consecutive failed password checks.
     * @param lockedUntil    when the lock ends, if it does.
     * @param tokenVersion   the session generation.
     */
    public SignInState {

        Objects.requireNonNull(accountId, "accountId");
    }

    /**
     * The state of an account that has never failed a sign-in.
     *
     * @param  accountId the account.
     * @return           no failures, no lock, generation zero.
     */
    public static SignInState initial(final UUID accountId) {

        return new SignInState(accountId, 0, null, 0L);
    }

    /**
     * Whether the account is locked at an instant.
     *
     * @param  now the instant.
     * @return     {@code true} while the lock has not ended.
     */
    public boolean isLockedAt(final Instant now) {

        return lockedUntil != null && lockedUntil.isAfter(now);
    }
}
