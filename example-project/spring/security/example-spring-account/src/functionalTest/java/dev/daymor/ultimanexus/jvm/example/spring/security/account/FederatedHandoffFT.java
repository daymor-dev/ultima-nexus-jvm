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

package dev.daymor.ultimanexus.jvm.example.spring.security.account;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcFederatedHandoffStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The application keeps the federated hand-off codes in the account table when it says so: the store is the module's,
 * a code redeems once even when many callers present it at the same time, and a replay is refused.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedHandoffFT extends AccountFixture {

    /** How many callers redeem the code at once. */
    private static final int RACERS = 16;

    /** How long a code has left. */
    private static final Duration LEFT = Duration.ofMinutes(1);

    /** The characters of a PKCE challenge. */
    private static final int CHALLENGE_LENGTH = 43;

    /** The hash of this test's code: the table is shared by the tests, and a spent code stays until the purge. */
    private final String hash = UUID.randomUUID().toString().replace("-", "").repeat(2);

    /** The store the broker would use. */
    @Autowired
    private FederatedHandoffStore store;

    private static FederatedHandoff handoff() {

        return new FederatedHandoff(
            new FederatedIdentity("google", "1084417", "m@example.org", true, "Malcolm", Map.of()),
            FederatedIntent.SIGN_IN, "sample-android", "app.sample:/callback", "c".repeat(CHALLENGE_LENGTH),
            Instant.now().plus(LEFT).truncatedTo(ChronoUnit.MILLIS));
    }

    @Test
    void shouldKeepTheCodesInTheAccountTable() {

        assertThat(store).isInstanceOf(JdbcFederatedHandoffStore.class);
    }

    @Test
    void shouldRedeemTheCodeOnceAndRefuseTheReplay() {

        final FederatedHandoff saved = handoff();
        store.save(hash, saved);

        assertThat(store.take(hash)).isEqualTo(saved);
        assertThat(store.take(hash)).isNull();
    }

    @Test
    void shouldLetExactlyOneOfManyCallersRedeemTheCode() throws InterruptedException, ExecutionException {

        store.save(hash, handoff());
        final List<Callable<FederatedHandoff>> callers = new ArrayList<>();

        for (int caller = 0; caller < RACERS; caller++) {

            callers.add(() -> store.take(hash));
        }
        final List<FederatedHandoff> taken = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(RACERS)) {

            for (final Future<FederatedHandoff> result: executor.invokeAll(callers)) {

                taken.add(result.get());
            }
        }

        assertThat(taken).filteredOn(handoff -> handoff != null).hasSize(1);
    }
}
