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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.LinkedProvider;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** The federated links over the real table: a key is linked once, whatever the number of racers. */
class FederatedLinkIT extends StoreItSupport {

    /** The key of another identity. */
    private static final String OTHER_KEY = "google:other";

    /** A provider. */
    private static final String GOOGLE = "google";

    /** Another provider. */
    private static final String GITHUB = "github";

    /** The key of the identity at the second provider. */
    private static final String GITHUB_KEY = "github:42";

    /** The key of the identity. */
    private static final String KEY = "google:1084417";

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldLinkKeyOnceWhateverTheNumberOfRacers(final Stores stores)
        throws InterruptedException, ExecutionException {

        final List<Callable<Boolean>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> await(stores.links().link(UUID.randomUUID(), GOOGLE, KEY)));
        }

        assertThat(inParallel(racers)).filteredOn(Boolean::booleanValue).hasSize(1);
        assertThat(await(stores.links().findAccount(KEY))).isNotNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldListTheProvidersOfOneAccountAndDeleteThem(final Stores stores) {

        final UUID account = UUID.randomUUID();
        await(stores.links().link(account, GOOGLE, KEY));
        await(stores.links().link(account, GITHUB, GITHUB_KEY));
        await(stores.links().link(UUID.randomUUID(), GOOGLE, OTHER_KEY));

        assertThat(await(stores.links().providersOf(account))).containsExactly(GITHUB, GOOGLE);
        assertThat(await(stores.links().providersOf(UUID.randomUUID()))).isEmpty();

        await(stores.links().deleteAllOf(account));

        assertThat(await(stores.links().findAccount(KEY))).isNull();
        assertThat(await(stores.links().findAccount(OTHER_KEY))).isNotNull();
    }

    private static UUID passwordless(final Stores stores, final String name) {

        return await(stores.directory()
            .create(new NewAccount(name, name + "@example.org", AccountStatus.ACTIVE, null, Set.of(USER), null))).id();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldListTheIdentitiesOfOneAccountWithProviderKeyAndDate(final Stores stores) {

        final UUID account = UUID.randomUUID();
        await(stores.links().link(account, GOOGLE, KEY));
        await(stores.links().link(account, GITHUB, GITHUB_KEY));
        await(stores.links().link(UUID.randomUUID(), GOOGLE, OTHER_KEY));

        final List<LinkedProvider> details = await(stores.links().detailsOf(account));

        assertThat(details).extracting(LinkedProvider::provider, LinkedProvider::key)
            .containsExactlyInAnyOrder(tuple(GOOGLE, KEY), tuple(GITHUB, GITHUB_KEY));
        assertThat(details).allSatisfy(detail -> assertThat(detail.linkedAt()).isNotNull());
        assertThat(await(stores.links().detailsOf(UUID.randomUUID()))).isEmpty();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRemoveProviderWhilePasswordIsTheOtherWayIn(final Stores stores) {

        final UUID account = await(stores.directory().create(newAccount("with-password", "wp@example.org"))).id();
        await(stores.links().link(account, GOOGLE, KEY));

        assertThat(await(stores.links().unlink(account, GITHUB))).as("nothing linked there").isFalse();
        assertThat(await(stores.links().unlink(account, GOOGLE))).isTrue();
        assertThat(await(stores.links().findAccount(KEY))).isNull();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldKeepLastWayInOfPasswordlessAccount(final Stores stores) {

        final UUID account = passwordless(stores, "no-password-one");
        await(stores.links().link(account, GOOGLE, KEY));

        assertThat(await(stores.links().unlink(account, GOOGLE))).isFalse();
        assertThat(await(stores.links().findAccount(KEY))).isEqualTo(account);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldRemoveOnlyProviderAskedForAndNotOfAnotherAccount(final Stores stores) {

        final UUID account = passwordless(stores, "no-password-two");
        final UUID other = passwordless(stores, "no-password-other");
        await(stores.links().link(account, GOOGLE, KEY));
        await(stores.links().link(account, GITHUB, GITHUB_KEY));
        await(stores.links().link(other, GITHUB, "github:other"));

        assertThat(await(stores.links().unlink(account, GITHUB))).isTrue();

        assertThat(await(stores.links().providersOf(account))).containsExactly(GOOGLE);
        assertThat(await(stores.links().providersOf(other))).containsExactly(GITHUB);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldNeverLeavePasswordlessAccountStrandedWhenRemovalsRace(final Stores stores)
        throws InterruptedException, ExecutionException {

        final UUID account = passwordless(stores, "no-password-race");
        await(stores.links().link(account, GOOGLE, KEY));
        await(stores.links().link(account, GITHUB, GITHUB_KEY));
        final List<Callable<Boolean>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            final String provider;

            if (racer % 2 == 0) {

                provider = GOOGLE;
            } else {

                provider = GITHUB;
            }
            racers.add(() -> await(stores.links().unlink(account, provider)));
        }

        assertThat(inParallel(racers)).filteredOn(Boolean::booleanValue).hasSize(1);
        assertThat(await(stores.links().providersOf(account))).hasSize(1);
    }
}
