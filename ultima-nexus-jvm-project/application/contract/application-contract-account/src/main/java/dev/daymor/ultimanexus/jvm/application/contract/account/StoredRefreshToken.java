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
 * A refresh token as stored: only the SHA-256 of its secret, never the secret.
 *
 * {@snippet :
 *
 * boolean live = token.isUsableAt(Instant.now());
 * }
 *
 * @param  accountId       the account.
 * @param  familyId        the sign-in the token descends from.
 * @param  tokenHash       the hexadecimal SHA-256 of the secret.
 * @param  expiresAt       when the token stops being exchangeable.
 * @param  familyExpiresAt the absolute end of the family, which no rotation extends.
 * @param  rotatedAt       when the token was exchanged, or {@code null} while it is unspent.
 * @param  revoked         whether the token or its family was revoked.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record StoredRefreshToken(
    UUID accountId, UUID familyId, String tokenHash, Instant expiresAt, Instant familyExpiresAt,
    @Nullable Instant rotatedAt, boolean revoked) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param accountId       the account.
     * @param familyId        the family.
     * @param tokenHash       the hash of the secret.
     * @param expiresAt       the token's end.
     * @param familyExpiresAt the family's end.
     * @param rotatedAt       when the token was exchanged, if it was.
     * @param revoked         whether it was revoked.
     */
    public StoredRefreshToken {

        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(familyId, "familyId");
        Objects.requireNonNull(tokenHash, "tokenHash");
        Objects.requireNonNull(expiresAt, "expiresAt");
        Objects.requireNonNull(familyExpiresAt, "familyExpiresAt");
    }

    /**
     * Whether the token may still be exchanged.
     *
     * @param  now the instant.
     * @return     {@code true} when it is unspent, not revoked and within both lifetimes.
     */
    public boolean isUsableAt(final Instant now) {

        return !revoked && rotatedAt == null && expiresAt.isAfter(now) && familyExpiresAt.isAfter(now);
    }

    @Override
    public String toString() {

        return "StoredRefreshToken[familyId=" + familyId + ", revoked=" + revoked + "]";
    }
}
