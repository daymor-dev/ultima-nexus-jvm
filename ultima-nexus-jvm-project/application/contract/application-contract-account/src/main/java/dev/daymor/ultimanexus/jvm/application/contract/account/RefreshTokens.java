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
 * Stores refresh tokens and settles which of two presentations of one token spends it.
 *
 * <p>
 * {@link #claim} is one conditional update: the database, not the caller, decides the winner of a race, so exactly
 * one of any number of concurrent exchanges of a token succeeds.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Boolean> won = tokens.claim(stored.tokenHash(), Instant.now());
 * }
 *
 * @author Malcolm Rozé
 * @see    StoredRefreshToken
 * @since  0.9.0
 */
public interface RefreshTokens {

    /**
     * Stores a token.
     *
     * @param  token the token.
     * @return       a publisher completing once it is stored.
     */
    Flow.Publisher<Void> save(StoredRefreshToken token);

    /**
     * Finds a token by the hash of its secret.
     *
     * @param  tokenHash the hexadecimal SHA-256 of the presented secret.
     * @return           a publisher emitting the token, or completing empty when there is none.
     */
    Flow.Publisher<StoredRefreshToken> findByHash(String tokenHash);

    /**
     * Marks an unspent, unrevoked token as exchanged.
     *
     * @param  tokenHash the hexadecimal SHA-256 of the token's secret.
     * @param  now       the instant recorded as the rotation.
     * @return           a publisher emitting {@code true} for the one caller whose update changed the row.
     */
    Flow.Publisher<Boolean> claim(String tokenHash, Instant now);

    /**
     * Revokes every token of a family, spent or not.
     *
     * @param  familyId the family.
     * @return          a publisher completing once the family is revoked.
     */
    Flow.Publisher<Void> revokeFamily(UUID familyId);

    /**
     * Revokes every token of an account.
     *
     * @param  accountId the account.
     * @return           a publisher completing once its tokens are revoked.
     */
    Flow.Publisher<Void> revokeAllOf(UUID accountId);

    /**
     * Deletes every token of an account, for the deletion of the account.
     *
     * @param  accountId the account.
     * @return           a publisher completing once they are deleted.
     */
    Flow.Publisher<Void> deleteAllOf(UUID accountId);
}
