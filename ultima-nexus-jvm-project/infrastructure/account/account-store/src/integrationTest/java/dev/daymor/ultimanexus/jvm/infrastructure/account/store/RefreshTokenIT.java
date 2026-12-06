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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredRefreshToken;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testcontainers integration test on a real PostgreSQL database: exactly one of many concurrent exchanges of a refresh
 * token wins, and a full sign-in, refresh and sign-out-everywhere runs over the real tables.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RefreshTokenIT extends StoreItSupport {

    /** A token that is claimed. */
    private static final String CLAIMED = "claimed";

    /** A token that is revoked with its family. */
    private static final String REVOKED_HASH = "revoked";

    /** The first token of the account whose tokens are revoked. */
    private static final String MINE_ONE = "mine-1";

    /** The second token of that account. */
    private static final String MINE_TWO = "mine-2";

    /** A token of another account. */
    private static final String THEIRS = "theirs";

    /** A token nobody stored. */
    private static final String UNKNOWN = "unknown";

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void claimIsWonByExactlyOneCaller(final Stores stores) throws InterruptedException, ExecutionException {

        final StoredRefreshToken token = token(UUID.randomUUID(), UUID.randomUUID(), CLAIMED);
        await(stores.tokens().save(token));
        final List<Callable<Boolean>> claims = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            claims.add(() -> await(stores.tokens().claim(token.tokenHash(), Instant.now())));
        }

        assertThat(inParallel(claims)).filteredOn(Boolean::booleanValue).hasSize(1);
        assertThat(await(stores.tokens().findByHash(CLAIMED)).rotatedAt()).isNotNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldNotClaimRevokedToken(final Stores stores) {

        final UUID family = UUID.randomUUID();
        final StoredRefreshToken token = token(UUID.randomUUID(), family, REVOKED_HASH);
        await(stores.tokens().save(token));

        await(stores.tokens().revokeFamily(family));

        assertThat(await(stores.tokens().claim(token.tokenHash(), Instant.now()))).isFalse();
        assertThat(await(stores.tokens().findByHash(REVOKED_HASH)).revoked()).isTrue();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRevokeEveryTokenOfAnAccountAndNoOtherAccountsToken(final Stores stores) {

        final UUID account = UUID.randomUUID();
        await(stores.tokens().save(token(account, UUID.randomUUID(), MINE_ONE)));
        await(stores.tokens().save(token(account, UUID.randomUUID(), MINE_TWO)));
        await(stores.tokens().save(token(UUID.randomUUID(), UUID.randomUUID(), THEIRS)));

        await(stores.tokens().revokeAllOf(account));

        assertThat(await(stores.tokens().findByHash(MINE_ONE)).revoked()).isTrue();
        assertThat(await(stores.tokens().findByHash(MINE_TWO)).revoked()).isTrue();
        assertThat(await(stores.tokens().findByHash(THEIRS)).revoked()).isFalse();
        assertThat(await(stores.tokens().findByHash(UNKNOWN))).isNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void concurrentRefreshOneWinner(final Stores stores) throws InterruptedException, ExecutionException {

        final Services services = services(stores);
        await(stores.directory().create(newAccount(USERNAME, null)));
        final TokenResponse pair = await(services.signIn().signIn(new SignInRequest(USERNAME, PASSWORD)));
        final List<Callable<Boolean>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> ReactorFlow.toMono(services.families().refresh(pair.refreshToken()))
                .map(refreshed -> true)
                .onErrorReturn(RefreshRefusedException.class, false)
                .block(WAIT));
        }

        assertThat(inParallel(racers)).filteredOn(Boolean::booleanValue).hasSize(1);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldSignInRefreshAndEndEverySessionOverTheRealTables(final Stores stores) {

        final Services services = services(stores);
        final Account account = await(stores.directory().create(newAccount(USERNAME, null)));

        final TokenResponse first = await(services.signIn().signIn(new SignInRequest(LOWERED, PASSWORD)));
        final TokenResponse second = await(services.families().refresh(first.refreshToken()));
        await(services.families().endAll(account.id()));

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThatThrownBy(() -> await(services.families().refresh(second.refreshToken())))
            .isInstanceOf(RefreshRefusedException.class);
        assertThat(await(stores.states().current(account.id())).tokenVersion()).isEqualTo(1L);
    }
}
