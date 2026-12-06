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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;

/**
 * A directory that forwards to another, for a test to override one operation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DelegatingDirectory implements AccountDirectory {

    /** The directory forwarded to. */
    private final AccountDirectory delegate;

    DelegatingDirectory(final AccountDirectory delegate) {

        this.delegate = delegate;
    }

    @Override
    public Flow.Publisher<Account> findById(final UUID id) {

        return delegate.findById(id);
    }

    @Override
    public Flow.Publisher<Account> findByUsername(final String username) {

        return delegate.findByUsername(username);
    }

    @Override
    public Flow.Publisher<Account> findByEmail(final String email) {

        return delegate.findByEmail(email);
    }

    @Override
    public Flow.Publisher<Account> create(final NewAccount account) {

        return delegate.create(account);
    }

    @Override
    public Flow.Publisher<Boolean> replacePasswordHash(
        final UUID id, final @Nullable String expected, final String replacement) {

        return delegate.replacePasswordHash(id, expected, replacement);
    }

    @Override
    public Flow.Publisher<Long> countActiveWithRole(final String role, final UUID excluding) {

        return delegate.countActiveWithRole(role, excluding);
    }

    @Override
    public Flow.Publisher<Long> count() {

        return delegate.count();
    }

    @Override
    public Flow.Publisher<Void> changeUsername(final UUID id, final String username) {

        return delegate.changeUsername(id, username);
    }

    @Override
    public Flow.Publisher<Void> changeEmail(final UUID id, final String email, final Instant verifiedAt) {

        return delegate.changeEmail(id, email, verifiedAt);
    }

    @Override
    public Flow.Publisher<Boolean> verifyEmail(final UUID id, final String email, final Instant verifiedAt) {

        return delegate.verifyEmail(id, email, verifiedAt);
    }

    @Override
    public Flow.Publisher<Boolean> overwritePasswordHash(final UUID id, final String hash) {

        return delegate.overwritePasswordHash(id, hash);
    }

    @Override
    public Flow.Publisher<Account> lockForDeletion(final UUID id) {

        return delegate.lockForDeletion(id);
    }

    @Override
    public Flow.Publisher<Boolean> delete(final UUID id) {

        return delegate.delete(id);
    }
}
