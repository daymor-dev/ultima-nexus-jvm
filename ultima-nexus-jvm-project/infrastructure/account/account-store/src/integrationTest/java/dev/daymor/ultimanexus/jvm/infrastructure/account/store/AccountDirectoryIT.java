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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testcontainers integration test on a real PostgreSQL database: the account directories of both stacks create, find,
 * refuse a taken name and replace a hash conditionally.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountDirectoryIT extends StoreItSupport {

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldCreateAndFindAnAccountWhateverTheLetterCase(final Stores stores) {

        final Account created = await(stores.directory().create(newAccount(USERNAME, "Malcolm@Example.org")));

        assertThat(await(stores.directory().findById(created.id())).roles()).containsExactlyInAnyOrder(USER, ADMIN);
        assertThat(await(stores.directory().findByUsername(SHOUTED)).id()).isEqualTo(created.id());
        assertThat(await(stores.directory().findByEmail("malcolm@example.ORG")).id()).isEqualTo(created.id());
        assertThat(await(stores.directory().findByUsername("nobody"))).isNull();
        assertThat(await(stores.directory().count())).isEqualTo(1L);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRefuseUsernameOrAnAddressThatIsTaken(final Stores stores) {

        await(stores.directory().create(newAccount(USERNAME, EMAIL)));

        assertThatThrownBy(() -> await(stores.directory().create(newAccount(SHOUTED, OTHER_EMAIL))))
            .isInstanceOf(AccountConflictException.class);
        assertThatThrownBy(() -> await(stores.directory().create(newAccount("other", "M@EXAMPLE.ORG"))))
            .isInstanceOf(AccountConflictException.class);
        assertThat(await(stores.directory().count())).isEqualTo(1L);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldKeepOnlyTheRolesOfTheAccountThatWasCreated(final Stores stores) {

        await(stores.directory().create(newAccount(USERNAME, EMAIL)));

        assertThatThrownBy(() -> await(stores.directory().create(newAccount(SHOUTED, OTHER_EMAIL))))
            .isInstanceOf(AccountConflictException.class);

        assertThat(StoreDatabase.template().queryForObject("SELECT count(*) FROM local_account_role", Integer.class))
            .isEqualTo(2);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldReplaceThePasswordHashOnlyWhenItIsStillTheOneRead(final Stores stores) {

        final Account created = await(stores.directory().create(newAccount(USERNAME, null)));

        assertThat(await(stores.directory().replacePasswordHash(created.id(), "{argon2}stale", REPLACEMENT))).isFalse();
        assertThat(await(stores.directory().replacePasswordHash(created.id(), created.passwordHash(), REPLACEMENT)))
            .isTrue();
        assertThat(await(stores.directory().findById(created.id())).passwordHash()).isEqualTo(REPLACEMENT);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldReplaceAnAbsentPasswordHash(final Stores stores) {

        final Account created = await(stores.directory()
            .create(new NewAccount("federated", null, AccountStatus.ACTIVE, null, Set.of(USER), null)));

        assertThat(await(stores.directory().replacePasswordHash(created.id(), null, "{argon2}first"))).isTrue();
        assertThat(await(stores.directory().replacePasswordHash(created.id(), null, "{argon2}second"))).isFalse();
    }

    @Test
    void shouldLetBlockingStoreReadWhatReactiveStoreWrote() {

        final List<Stores> stacks = StoreDatabase.stacks().toList();
        final Account created = await(stacks.get(1).directory().create(newAccount(USERNAME, EMAIL)));

        assertThat(await(stacks.get(0).directory().findById(created.id())).username()).isEqualTo(USERNAME);
    }
}
