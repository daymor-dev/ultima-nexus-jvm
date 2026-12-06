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

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Flow;

/**
 * Keeps the one-time codes of the verification, reset and change flows.
 *
 * <p>
 * A code is redeemed by one conditional statement ({@link #claim}), never by a read and a write: two requests
 * presenting the same code must produce exactly one winner.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Boolean> won = tokens.claim(hash, "PASSWORD_RESET", Instant.now());
 * }
 *
 * @author Malcolm Rozé
 * @see    StoredOneTimeToken
 * @since  0.9.0
 */
public interface OneTimeTokens {

    /**
     * Stores a code.
     *
     * @param  token the code to store.
     * @return       a publisher completing once the code is stored.
     */
    Flow.Publisher<Void> save(StoredOneTimeToken token);

    /**
     * Finds a code by the hash of its secret.
     *
     * @param  tokenHash the SHA-256 of the presented secret.
     * @return           a publisher emitting the code, or completing empty when there is none.
     */
    Flow.Publisher<StoredOneTimeToken> findByHash(String tokenHash);

    /**
     * Finds the code an account could still redeem for a purpose: the latest one issued that is unused and has not
     * expired.
     *
     * @param  accountId the account.
     * @param  purpose   the purpose.
     * @param  now       the instant to judge expiry at.
     * @return           a publisher emitting the code, or completing empty when none is open.
     */
    Flow.Publisher<StoredOneTimeToken> findOpen(UUID accountId, String purpose, Instant now);

    /**
     * Redeems a code: marks it consumed when it is unused, of the given purpose and not expired.
     *
     * @param  tokenHash the SHA-256 of the presented secret.
     * @param  purpose   the purpose the caller needs.
     * @param  now       the instant to judge at.
     * @return           a publisher emitting {@code true} for the one caller that consumed it and {@code false}
     *                   for every other.
     */
    Flow.Publisher<Boolean> claim(String tokenHash, String purpose, Instant now);

    /**
     * Consumes every unused code of an account for a purpose, so a newly issued code replaces the earlier ones.
     *
     * @param  accountId the account.
     * @param  purpose   the purpose.
     * @param  now       when they were consumed.
     * @return           a publisher completing once they are consumed.
     */
    Flow.Publisher<Void> supersede(UUID accountId, String purpose, Instant now);

    /**
     * When the latest code of an account for a purpose was issued, for the resend interval.
     *
     * @param  accountId the account.
     * @param  purpose   the purpose.
     * @return           a publisher emitting the instant, or completing empty when none was ever issued.
     */
    Flow.Publisher<Instant> latestIssuedAt(UUID accountId, String purpose);

    /**
     * Deletes every code of an account, for the deletion of the account.
     *
     * @param  accountId the account.
     * @return           a publisher completing once they are deleted.
     */
    Flow.Publisher<Void> deleteAllOf(UUID accountId);
}
