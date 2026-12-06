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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InMemoryFederatedHandoffStore}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InMemoryFederatedHandoffStoreTest {

    /** The hash a probe keeps its hand-off under. */
    private static final String HASH = "hash-of-a-code";

    /** A second hash. */
    private static final String OTHER_HASH = "hash-of-another-code";

    /** Room for one hand-off only. */
    private static final int ONE = 1;

    /** A store with room for one hand-off, on a fixed clock. */
    private final InMemoryFederatedHandoffStore store
        = new InMemoryFederatedHandoffStore(FederatedBrokerFixtures.fixedClock(), ONE);

    @Test
    void shouldHandOverKeptHandoffOnce() {

        store.save(HASH, handoffExpiringLater());
        store.take(HASH);

        assertThat(store.take(HASH)).isNull();
    }

    @Test
    void shouldReturnKeptHandoffWhenTaken() {

        final FederatedHandoff handoff = handoffExpiringLater();
        store.save(HASH, handoff);

        assertThat(store.take(HASH)).isEqualTo(handoff);
    }

    @Test
    void shouldRefuseNewHandoffWhenFull() {

        store.save(HASH, handoffExpiringLater());

        assertThatThrownBy(() -> store.save(OTHER_HASH, handoffExpiringLater()))
            .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldMakeRoomByDroppingExpiredHandoffs() {

        store.save(HASH, FederatedBrokerFixtures.desktopRequest()
            .handoffFor(FederatedBrokerFixtures.IDENTITY, FederatedBrokerFixtures.NOW));
        store.save(OTHER_HASH, handoffExpiringLater());

        assertThat(store.take(HASH)).isNull();
    }

    /**
     * A hand-off still redeemable at the fixed clock's instant.
     *
     * @return The hand-off.
     */
    private static FederatedHandoff handoffExpiringLater() {

        return FederatedBrokerFixtures.desktopRequest()
            .handoffFor(FederatedBrokerFixtures.IDENTITY,
                FederatedBrokerFixtures.NOW.plus(FederatedBrokerFixtures.CODE_LIFETIME));
    }
}
