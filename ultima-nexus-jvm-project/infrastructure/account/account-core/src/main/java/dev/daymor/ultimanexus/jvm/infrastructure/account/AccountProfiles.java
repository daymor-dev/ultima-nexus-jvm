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

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reads an account's profile for its owner, including an address change that still waits for its code.
 *
 * {@snippet :
 *
 * AccountProfile profile = Publishers.await(profiles.of(accountId));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountProfiles {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The one-time codes, where a requested change of address waits for its confirmation. */
    private final OneTimeTokenService codes;

    /**
     * Creates the reader.
     *
     * @param directory the directory of accounts.
     * @param codes     the one-time codes.
     */
    public AccountProfiles(final AccountDirectory directory, final OneTimeTokenService codes) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.codes = Objects.requireNonNull(codes, "codes");
    }

    /**
     * Reads the profile of an account.
     *
     * {@snippet :
     *
     * Flow.Publisher<AccountProfile> profile = profiles.of(accountId);
     * }
     *
     * @param  accountId the account.
     * @return           a publisher emitting the profile, or completing empty when there is no such account.
     */
    public Flow.Publisher<AccountProfile> of(final UUID accountId) {

        return ReactorFlow.toFlow(ReactorFlow.toMono(directory.findById(accountId))
            .flatMap(account -> codes.open(accountId, OneTimePurpose.EMAIL_CHANGE)
                .filter(token -> token.email() != null)
                .map(token -> new AccountProfile.PendingEmail(Objects.requireNonNull(token.email()), token.expiresAt()))
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .map(pending -> profile(account, pending))));
    }

    private static AccountProfile profile(final Account account, final Optional<AccountProfile.PendingEmail> pending) {

        return new AccountProfile(account.id(), account.username(), account.email(), account.emailVerifiedAt() != null,
            account.hasPassword(), account.roles(), pending.orElse(null));
    }
}
