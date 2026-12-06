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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;
import dev.daymor.ultimanexus.jvm.infrastructure.account.KeepOneWithRole;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordHashing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The module's own guard over the real tables, on both stores: the last active holder of the role is refused and stays,
 * and of two holders deleted at the same moment exactly one is deleted.
 */
class KeepOneWithRoleIT extends StoreItSupport {

    /** The other administrator's username. */
    private static final String OTHER_ADMIN = "ada";

    /** The other administrator's address. */
    private static final String OTHER_ADMIN_EMAIL = "ada@example.org";

    /** The accounts table. */
    private static final String COUNT_ACCOUNTS = "SELECT count(*) FROM local_account";

    private static Callable<Boolean> deletion(final FlowServices flows, final Account account) {

        return () -> {

            try {

                await(flows.deletion().delete(account.id(), Map.of(), PASSWORD));
                return true;
            } catch (final AccountDeletionRefusedException refused) {

                assertThat(refused.getCode()).isEqualTo(KeepOneWithRole.CODE);
                return false;
            }
        };
    }

    private static List<AccountDeletionListener> guard(final Stores stores) {

        return List.of(new KeepOneWithRole(stores.directory(), ADMIN));
    }

    private static int accounts() {

        return StoreDatabase.template().queryForObject(COUNT_ACCOUNTS, Integer.class);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldLetExactlyOneOfTwoSimultaneousDeletionsOfTheLastTwoHoldersSucceed(final Stores stores)
        throws InterruptedException, ExecutionException {

        final FlowServices flows = FlowServices.over(stores, new CapturedMails(), guard(stores));
        final Account first = await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        final Account second = await(stores.directory().create(newAccount(OTHER_ADMIN, OTHER_ADMIN_EMAIL)));

        final List<Boolean> outcomes = inParallel(List.of(deletion(flows, first), deletion(flows, second)));

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(accounts()).as("one holder is left").isEqualTo(1);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldDeleteBothHoldersWhenNoRuleIsConfigured(final Stores stores)
        throws InterruptedException, ExecutionException {

        final FlowServices flows = FlowServices.over(stores, new CapturedMails());
        final Account first = await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        final Account second = await(stores.directory().create(newAccount(OTHER_ADMIN, OTHER_ADMIN_EMAIL)));

        final List<Boolean> outcomes = inParallel(List.of(deletion(flows, first), deletion(flows, second)));

        assertThat(outcomes).as("without the rule nothing stops the last holder").containsExactly(true, true);
        assertThat(accounts()).isZero();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRefuseTheOnlyActiveHolderAndKeepItsRow(final Stores stores) {

        final FlowServices flows = FlowServices.over(stores, new CapturedMails(), guard(stores));
        final Account only = await(stores.directory().create(newAccount(USERNAME, EMAIL)));

        assertThatThrownBy(() -> await(flows.deletion().delete(only.id(), Map.of(), PASSWORD))).isInstanceOfSatisfying(
            AccountDeletionRefusedException.class,
            refused -> assertThat(refused.getCode()).isEqualTo("last_administrator"));

        assertThat(await(stores.directory().findById(only.id()))).isNotNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldDeleteAnAccountWithoutTheRoleWhileTheOnlyHolderRemains(final Stores stores) {

        final FlowServices flows = FlowServices.over(stores, new CapturedMails(), guard(stores));
        await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        final Account member = await(stores.directory()
            .create(new NewAccount(OTHER_ADMIN, OTHER_ADMIN_EMAIL, AccountStatus.ACTIVE,
                PasswordHashing.withDefaults().encode(PASSWORD), Set.of(USER), null)));

        await(flows.deletion().delete(member.id(), Map.of(), PASSWORD));

        assertThat(accounts()).isEqualTo(1);
    }
}
