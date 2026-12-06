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

import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Decision D1 at the service: a hash weaker than the configured cost, or of an older algorithm, is replaced after a
 * successful sign-in, conditionally, and a failure to store the replacement never fails the sign-in.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SignInRehashTest {

    /** The weaker Argon2id cost, in KiB, of a hash an earlier system wrote. */
    private static final int WEAK_MEMORY_KIB = 16_384;

    /** The salt, in bytes, of an earlier system's hash. */
    private static final int SALT_BYTES = 16;

    /** The output, in bytes, of an earlier system's hash. */
    private static final int HASH_BYTES = 32;

    /** The id of Argon2id hashes. */
    private static final String ARGON2_ID = "{argon2}";

    /** The prefix of an Argon2id hash. */
    private static final String ARGON2_PREFIX = "{argon2}$argon2id$";

    /** The prefix of a bcrypt hash. */
    private static final String BCRYPT_PREFIX = "{bcrypt}";

    /** The hash a concurrent password change stored. */
    private static final String CHANGED_HASH = "{argon2}changed";

    private static SignInRequest request() {

        return new SignInRequest(AccountFixture.USERNAME, AccountFixture.PASSWORD);
    }

    private static String weakHash() {

        return ARGON2_ID
            + new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, 1, WEAK_MEMORY_KIB, 2).encode(AccountFixture.PASSWORD);
    }

    private static String bcryptHash() {

        return BCRYPT_PREFIX + new BCryptPasswordEncoder().encode(AccountFixture.PASSWORD);
    }

    private static Account withHash(final Account account, final String hash) {

        return new Account(account.id(), account.username(), account.email(), account.status(), hash, account.roles(),
            account.emailVerifiedAt());
    }

    @Test
    void weakHashIsUpgradedOnLogin() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final String weak = weakHash();
        fixture.accounts.put(withHash(account, weak));

        fixture.signInAs(AccountFixture.USERNAME);

        final String stored = fixture.accounts.get(account.id()).passwordHash();
        assertThat(stored).startsWith(ARGON2_PREFIX).isNotEqualTo(weak).contains("m=19456");
        assertThat(AccountFixture.sharedHashing().needsRehash(stored)).isFalse();
        assertThat(AccountFixture.sharedHashing().matches(AccountFixture.PASSWORD, stored)).isTrue();
        assertThat(fixture.events.all()).extracting(AccountEvent::type).contains(AccountEventType.PASSWORD_REHASHED);
    }

    @Test
    void aBcryptHashIsUpgradedOnLogin() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        fixture.accounts.put(withHash(account, bcryptHash()));

        fixture.signInAs(AccountFixture.USERNAME);

        assertThat(fixture.accounts.get(account.id()).passwordHash()).startsWith(ARGON2_PREFIX);
    }

    @Test
    void aCurrentHashIsLeftAlone() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final String before = account.passwordHash();

        fixture.signInAs(AccountFixture.USERNAME);

        assertThat(fixture.accounts.get(account.id()).passwordHash()).isEqualTo(before);
    }

    @Test
    void shouldNotUndoPasswordChangeThatLandedBetweenTheReadAndTheReplacement() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final String weak = weakHash();
        fixture.accounts.put(withHash(account, weak));
        final AccountDirectory racing = new DelegatingDirectory(fixture.accounts) {

            @Override
            public Flow.Publisher<Account> findByUsername(final String username) {

                return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

                    final Account read = fixture.accounts.get(account.id());
                    fixture.accounts.put(withHash(read, CHANGED_HASH));
                    return read;
                }));
            }
        };
        final SignInService service = new SignInService(racing, fixture.states, AccountFixture.sharedHashing(),
            fixture.families, fixture.settings, fixture.clock, fixture.events);

        Publishers.await(service.signIn(request()));

        assertThat(fixture.accounts.get(account.id()).passwordHash()).isEqualTo(CHANGED_HASH);
    }

    @Test
    void shouldStillSignInWhenTheUpgradedHashCannotBeStored() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        fixture.accounts.put(withHash(account, bcryptHash()));
        final AccountDirectory failing = new DelegatingDirectory(fixture.accounts) {

            @Override
            public Flow.Publisher<Boolean> replacePasswordHash(
                final UUID id, final @Nullable String expected, final String replacement) {

                return ReactorFlow.toFlow(Mono.error(new IllegalStateException("the store is down")));
            }
        };
        final SignInService service = new SignInService(failing, fixture.states, AccountFixture.sharedHashing(),
            fixture.families, fixture.settings, fixture.clock, fixture.events);

        final TokenResponse pair = Publishers.await(service.signIn(request()));

        assertThat(pair.accessToken()).isNotBlank();
        assertThat(fixture.accounts.get(account.id()).passwordHash()).startsWith(BCRYPT_PREFIX);
    }
}
