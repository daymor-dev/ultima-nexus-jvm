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
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * A one-time code as it is stored: the SHA-256 of the secret, never the secret.
 *
 * <p>
 * The hash and the address do not appear in {@link #toString()}.
 * </p>
 *
 * {@snippet :
 *
 * StoredOneTimeToken stored = new StoredOneTimeToken(accountId, "PASSWORD_RESET", hash, expiresAt, null, null, now);
 * }
 *
 * @param  accountId  the account the code was issued for.
 * @param  purpose    what the code may be used for.
 * @param  tokenHash  the SHA-256 of the secret, in hexadecimal.
 * @param  expiresAt  when the code stops working.
 * @param  consumedAt when the code was redeemed, or {@code null} while it is unused.
 * @param  email      the address the code is bound to (the new address of a change, the old one of a report), or
 *                    {@code null}.
 * @param  createdAt  when the code was issued.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record StoredOneTimeToken(
    UUID accountId, String purpose, String tokenHash, Instant expiresAt, @Nullable Instant consumedAt,
    @Nullable String email, Instant createdAt) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param accountId  the account.
     * @param purpose    the purpose.
     * @param tokenHash  the hash of the secret.
     * @param expiresAt  when the code stops working.
     * @param consumedAt when the code was redeemed, if it was.
     * @param email      the address the code is bound to, if any.
     * @param createdAt  when the code was issued.
     */
    public StoredOneTimeToken {

        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(tokenHash, "tokenHash");
        Objects.requireNonNull(expiresAt, "expiresAt");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    /**
     * Whether the code can still be redeemed for a purpose.
     *
     * {@snippet :
     *
     * boolean redeemable = stored.isRedeemableFor("PASSWORD_RESET", Instant.now());
     * }
     *
     * @param  expected the purpose the caller needs.
     * @param  now      the instant to judge at.
     * @return          {@code true} when the purpose matches, the code is unused and has not expired.
     */
    public boolean isRedeemableFor(final String expected, final Instant now) {

        return purpose.equals(expected) && consumedAt == null && expiresAt.isAfter(now);
    }

    @Override
    public String toString() {

        return "StoredOneTimeToken[purpose=" + purpose + ", consumed=" + (consumedAt != null) + "]";
    }
}
