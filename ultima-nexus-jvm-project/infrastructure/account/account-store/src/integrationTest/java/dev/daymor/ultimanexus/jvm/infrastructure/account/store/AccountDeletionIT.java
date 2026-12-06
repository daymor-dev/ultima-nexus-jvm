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

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionBusyException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Deleting an account over the real tables: the guard decides before anything changes, two simultaneous deletions of
 * the last two administrators leave exactly one, a failure rolls every row back, and a lock wait is bounded.
 */
class AccountDeletionIT extends StoreItSupport {

    /** The roles table. */
    private static final String ROLES = "local_account_role";

    /** The refresh-token table. */
    private static final String TOKENS = "account_refresh_token";

    /** The sign-in-state table. */
    private static final String STATES = "account_sign_in_state";

    /** The longest a lock wait lasts in the busy test. */
    private static final Duration SHORT_LOCK = Duration.ofMillis(500);

    /** Takes the advisory lock every deletion takes, for as long as the connection's transaction lasts. */
    private static final String HOLD_THE_LOCK
        = "SELECT pg_advisory_xact_lock(" + AccountSql.DELETION_NAMESPACE + ", " + AccountSql.DELETION_KEY + ")";

    /** Counts the rows of a table. */
    private static final String COUNT = "SELECT count(*) FROM ";

    /** The other administrator's username. */
    private static final String OTHER_ADMIN = "ada";

    /** The other administrator's address. */
    private static final String OTHER_ADMIN_EMAIL = "ada@example.org";

    private static int rows(final String table) {

        return StoreDatabase.template().queryForObject(COUNT + table, Integer.class);
    }

    private static Callable<Boolean> deletion(final FlowServices flows, final Account account) {

        return () -> {

            try {

                await(flows.deletion().delete(account.id(), Map.of(), PASSWORD));
                return true;
            } catch (final AccountDeletionRefusedException refused) {

                assertThat(refused.getCode()).isEqualTo(LastAdministratorGuard.CODE);
                return false;
            }
        };
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldLetExactlyOneOfTwoSimultaneousDeletionsOfTheLastTwoAdministratorsSucceed(final Stores stores)
        throws InterruptedException, ExecutionException {

        final FlowServices flows
            = FlowServices.over(stores, new CapturedMails(), List.of(new LastAdministratorGuard()));
        final Account first = await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        final Account second = await(stores.directory().create(newAccount(OTHER_ADMIN, OTHER_ADMIN_EMAIL)));

        final List<Boolean> outcomes = inParallel(List.of(deletion(flows, first), deletion(flows, second)));

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(rows("local_account")).as("one administrator is left").isEqualTo(1);
        assertThat(rows(ROLES)).as("with its roles").isEqualTo(2);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldKeepThePersonSignedInWhenGuardRefuses(final Stores stores) {

        final FlowServices flows
            = FlowServices.over(stores, new CapturedMails(), List.of(new LastAdministratorGuard()));
        final Account only = await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        final TokenResponse session = await(flows.signIn().signIn(new SignInRequest(USERNAME, PASSWORD)));

        assertThatThrownBy(() -> await(flows.deletion().delete(only.id(), Map.of(), PASSWORD)))
            .isInstanceOf(AccountDeletionRefusedException.class);

        assertThat(await(stores.directory().findById(only.id()))).isNotNull();
        assertThat(await(services(stores).families().refresh(session.refreshToken())).refreshToken())
            .as("the refusal did not end the session")
            .isNotBlank();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRollBackEveryRowWhenTheCleanupAfterTheDeletionFails(final Stores stores) {

        final FlowServices flows = FlowServices.over(stores, new CapturedMails(), List.of(new BrokenCleanup()));
        final Account account = await(stores.directory().create(newAccount(USERNAME, EMAIL)));
        await(flows.signIn().signIn(new SignInRequest(USERNAME, PASSWORD)));
        final int tokens = rows(TOKENS);
        final int states = rows(STATES);

        assertThatThrownBy(() -> await(flows.deletion().delete(account.id(), Map.of(), PASSWORD)))
            .isInstanceOf(IllegalStateException.class);

        assertThat(await(stores.directory().findById(account.id()))).as("the account row is back").isNotNull();
        assertThat(rows(ROLES)).isEqualTo(2);
        assertThat(rows(TOKENS)).as("the sessions are back").isEqualTo(tokens).isPositive();
        assertThat(rows(STATES)).isEqualTo(states);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldFailBusyWhenAnotherDeletionHoldsTheLockLongerThanTheBound(final Stores stores) throws SQLException {

        final Stores impatient = StoreDatabase.withLockTimeout(stores, SHORT_LOCK);
        final FlowServices flows = FlowServices.over(impatient, new CapturedMails());
        final Account account = await(stores.directory().create(newAccount(USERNAME, EMAIL)));

        try (Connection holder = StoreDatabase.dataSource().getConnection()) {

            holder.setAutoCommit(false);
            holder.createStatement().execute(HOLD_THE_LOCK);

            assertThatThrownBy(() -> await(flows.deletion().delete(account.id(), Map.of(), PASSWORD)))
                .isInstanceOf(AccountDeletionBusyException.class);
            holder.rollback();
        }

        assertThat(await(stores.directory().findById(account.id()))).as("nothing changed").isNotNull();
        await(flows.deletion().delete(account.id(), Map.of(), PASSWORD));
        assertThat(await(stores.directory().findById(account.id()))).as("and it works once the lock is free").isNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRefuseToLockOutsideTransaction(final Stores stores) {

        final Account account = await(stores.directory().create(newAccount(USERNAME, EMAIL)));

        assertThatThrownBy(() -> await(stores.directory().lockForDeletion(account.id())))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("inside a transaction");
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldAnswerNothingWhenTheAccountIsGone(final Stores stores) {

        final List<Account> locked = new ArrayList<>();
        final Flow.Publisher<Void> inside = ReactorFlow.toFlow(
            ReactorFlow.toMono(stores.directory().lockForDeletion(UUID.randomUUID())).doOnNext(locked::add).then());

        await(StoreDatabase.transaction(stores).required(inside));

        assertThat(locked).isEmpty();
    }
}
