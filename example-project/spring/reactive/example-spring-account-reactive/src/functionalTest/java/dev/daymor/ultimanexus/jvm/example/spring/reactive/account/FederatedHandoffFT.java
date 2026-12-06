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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.account;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.R2dbcFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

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

    /** How long a blocking read may take. */
    private static final Duration WAIT = Duration.ofSeconds(60);

    /** The hash of this test's code: the table is shared by the tests, and a spent code stays until the purge. */
    private final String hash = UUID.randomUUID().toString().replace("-", "").repeat(2);

    /** The store the broker would use. */
    @Autowired
    private ReactiveFederatedHandoffStore store;

    private static FederatedHandoff handoff() {

        return new FederatedHandoff(
            new FederatedIdentity("google", "1084417", "m@example.org", true, "Malcolm", Map.of()),
            FederatedIntent.SIGN_IN, "sample-android", "app.sample:/callback", "c".repeat(CHALLENGE_LENGTH),
            Instant.now().plus(LEFT).truncatedTo(ChronoUnit.MILLIS));
    }

    private Mono<FederatedHandoff> take() {

        return ReactorFlow.toMono(store.take(hash));
    }

    @Test
    void shouldKeepTheCodesInTheAccountTable() {

        assertThat(store).isInstanceOf(R2dbcFederatedHandoffStore.class);
    }

    @Test
    void shouldRedeemTheCodeOnceAndRefuseTheReplay() {

        final FederatedHandoff saved = handoff();
        ReactorFlow.toMono(store.save(hash, saved)).block(WAIT);

        assertThat(take().block(WAIT)).isEqualTo(saved);
        assertThat(take().block(WAIT)).isNull();
    }

    @Test
    void shouldLetExactlyOneOfManyCallersRedeemTheCode() {

        ReactorFlow.toMono(store.save(hash, handoff())).block(WAIT);

        final Long redeemed = Flux.range(0, RACERS).flatMap(caller -> take(), RACERS).count().block(WAIT);

        assertThat(redeemed).isEqualTo(1L);
    }
}
