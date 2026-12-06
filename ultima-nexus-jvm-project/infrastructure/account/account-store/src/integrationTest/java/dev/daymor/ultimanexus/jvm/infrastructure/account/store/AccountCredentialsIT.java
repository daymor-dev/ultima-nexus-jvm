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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** What the directory writes for the credential flows, over the real tables. */
class AccountCredentialsIT extends StoreItSupport {

    /** Another username. */
    private static final String OTHER_NAME = "other";

    /** A stored hash. */
    private static final String HASH = "{argon2}x";

    /** The address the account moves to. */
    private static final String MOVED = "moved@example.org";

    /** A new username. */
    private static final String RENAMED = "renamed";

    /** The hash of a token of the account. */
    private static final String MINE = "mine";

    /** The hash of a token of another account. */
    private static final String THEIRS = "theirs";

    private static Account pending(final Stores stores, final String username, final String email) {

        return await(stores.directory()
            .create(new NewAccount(username, email, AccountStatus.PENDING, HASH, Set.of(USER), null)));
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldChangeTheUsernameAndRefuseOneThatIsTaken(final Stores stores) {

        final Account first = await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        await(stores.directory().create(newAccount(OTHER_NAME, OTHER_EMAIL)));

        await(stores.directory().changeUsername(first.id(), RENAMED));

        assertThat(await(stores.directory().findById(first.id())).username()).isEqualTo(RENAMED);
        assertThatThrownBy(() -> await(stores.directory().changeUsername(first.id(), "OTHER")))
            .isInstanceOf(AccountConflictException.class);
        assertThat(await(stores.directory().findById(first.id())).username()).isEqualTo(RENAMED);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldChangeTheAddressMarkItConfirmedAndRefuseOneThatIsTaken(final Stores stores) {

        final Account first = await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        await(stores.directory().create(newAccount(OTHER_NAME, OTHER_EMAIL)));
        final Instant confirmed = Instant.now();

        await(stores.directory().changeEmail(first.id(), MOVED, confirmed));

        final Account moved = await(stores.directory().findById(first.id()));
        assertThat(moved.email()).isEqualTo(MOVED);
        assertThat(moved.emailVerifiedAt()).isNotNull();
        assertThatThrownBy(() -> await(stores.directory().changeEmail(first.id(), "OTHER@example.org", confirmed)))
            .isInstanceOf(AccountConflictException.class);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldConfirmOnlyTheAddressTheCodeWasSentToAndActivatePendingAccount(final Stores stores) {

        final Account waiting = pending(stores, USERNAME, EMAIL);
        final Instant now = Instant.now();

        assertThat(await(stores.directory().verifyEmail(waiting.id(), OTHER_EMAIL, now))).isFalse();
        assertThat(await(stores.directory().findById(waiting.id())).status()).isEqualTo(AccountStatus.PENDING);

        assertThat(await(stores.directory().verifyEmail(waiting.id(), "M@EXAMPLE.ORG", now))).isTrue();

        final Account confirmed = await(stores.directory().findById(waiting.id()));
        assertThat(confirmed.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(confirmed.emailVerifiedAt()).isNotNull();
        assertThat(await(stores.directory().verifyEmail(UUID.randomUUID(), EMAIL, now))).isFalse();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldKeepDisabledAccountDisabledWhenItsAddressIsConfirmed(final Stores stores) {

        final Account disabled = await(stores.directory()
            .create(new NewAccount(USERNAME, EMAIL, AccountStatus.DISABLED, HASH, Set.of(USER), null)));

        assertThat(await(stores.directory().verifyEmail(disabled.id(), EMAIL, Instant.now()))).isTrue();

        assertThat(await(stores.directory().findById(disabled.id())).status()).isEqualTo(AccountStatus.DISABLED);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldOverwriteThePasswordHashWhateverItWas(final Stores stores) {

        final Account first = await(stores.directory().create(newAccount(USERNAME, EMAIL)));

        assertThat(await(stores.directory().overwritePasswordHash(first.id(), REPLACEMENT))).isTrue();
        assertThat(await(stores.directory().findById(first.id())).passwordHash()).isEqualTo(REPLACEMENT);
        assertThat(await(stores.directory().overwritePasswordHash(UUID.randomUUID(), REPLACEMENT))).isFalse();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldDeleteTheAccountItsRolesAndWhatHangsOffIt(final Stores stores) {

        final Account first = await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        final Account other = await(stores.directory().create(newAccount(OTHER_NAME, OTHER_EMAIL)));
        final UUID family = UUID.randomUUID();
        await(stores.tokens().save(token(first.id(), family, MINE)));
        await(stores.tokens().save(token(other.id(), UUID.randomUUID(), THEIRS)));
        await(stores.sessions().begin(family, first.id(), Instant.now()));
        await(stores.states().incrementFailures(first.id()));

        await(stores.tokens().deleteAllOf(first.id()));
        await(stores.sessions().deleteAllOf(first.id()));
        await(stores.states().deleteOf(first.id()));

        assertThat(await(stores.directory().delete(first.id()))).isTrue();
        assertThat(await(stores.directory().delete(first.id()))).isFalse();
        assertThat(await(stores.directory().findById(first.id()))).isNull();
        assertThat(await(stores.tokens().findByHash(MINE))).isNull();
        assertThat(await(stores.tokens().findByHash(THEIRS))).isNotNull();
        assertThat(await(stores.sessions().authenticatedAt(family))).isNull();
        assertThat(await(stores.states().current(first.id())).failedAttempts()).isZero();
        assertThat(StoreDatabase.template().queryForObject("SELECT count(*) FROM local_account_role", Integer.class))
            .as("only the roles of the other account remain")
            .isEqualTo(2);
        assertThat(await(stores.directory().findById(other.id()))).isNotNull();
    }
}
