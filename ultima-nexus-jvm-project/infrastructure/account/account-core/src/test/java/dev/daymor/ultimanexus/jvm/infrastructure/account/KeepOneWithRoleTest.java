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

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves the built-in guard refuses to delete the last active account holding the configured role, and only that one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KeepOneWithRoleTest {

    /** The role the guard protects. */
    private static final String ADMIN = "ADMIN";

    /** Another role. */
    private static final String USER = "USER";

    /** Another person. */
    private static final String BOB = "bob";

    /** The accounts. */
    private final InMemoryAccounts accounts = new InMemoryAccounts();

    /** The guard under test. */
    private final KeepOneWithRole guard = new KeepOneWithRole(accounts, ADMIN);

    private Account put(final String username, final AccountStatus status, final String... roles) {

        return accounts.put(
            new Account(UUID.randomUUID(), username, username + "@example.org", status, null, Set.of(roles), null));
    }

    @Test
    void shouldRefuseWhenTheAccountIsTheOnlyActiveHolderOfTheRole() {

        final Account only = put("ada", AccountStatus.ACTIVE, ADMIN, USER);
        put(BOB, AccountStatus.ACTIVE, USER);

        assertThatThrownBy(() -> Publishers.await(guard.beforeDelete(only)))
            .isInstanceOfSatisfying(AccountDeletionRefusedException.class, refused -> {

                assertThat(refused.getCode()).isEqualTo(KeepOneWithRole.CODE).isEqualTo("last_administrator");
                assertThat(refused.getMessage()).isEqualTo(KeepOneWithRole.MESSAGE);
            });
    }

    @Test
    void shouldAllowWhenAnotherActiveAccountHoldsTheRole() {

        final Account first = put("ada", AccountStatus.ACTIVE, ADMIN);
        put(BOB, AccountStatus.ACTIVE, ADMIN);

        Publishers.await(guard.beforeDelete(first));
    }

    @Test
    void shouldNotCountAnotherHolderThatCannotSignIn() {

        final Account first = put("ada", AccountStatus.ACTIVE, ADMIN);
        put(BOB, AccountStatus.DISABLED, ADMIN);

        assertThatThrownBy(() -> Publishers.await(guard.beforeDelete(first)))
            .isInstanceOf(AccountDeletionRefusedException.class);
    }

    @Test
    void shouldAllowDeletingAnAccountWithoutTheRole() {

        final Account member = put(BOB, AccountStatus.ACTIVE, USER);

        Publishers.await(guard.beforeDelete(member));
    }

    @Test
    void shouldAllowDeletingHolderThatCannotSignInAnyway() {

        final Account disabled = put(BOB, AccountStatus.DISABLED, ADMIN);

        Publishers.await(guard.beforeDelete(disabled));
    }

    @Test
    void shouldRefuseBlankRole() {

        assertThatThrownBy(() -> new KeepOneWithRole(accounts, " ")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("role");
    }
}
