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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.time.Duration;
import java.time.Instant;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves a consumed message creates a trip together with its legs under the tenant it names: the consumer binds the
 * message's tenant, so the trip and every leg land in that tenant's partition of the tables.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=tripWithLegsCreate")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class TripMessagingTenantFT {

    /** The generated create consumer's binding, which the test binder also uses as its destination. */
    private static final String CREATE_BINDING = "tripWithLegsCreate-in-0";

    /** The tenant the message names. */
    private static final String ACME = "acme";

    /** The tenant that must see nothing of the first tenant's trip. */
    private static final String GLOBEX = "globex";

    /** Maximum wait for the consumer to write. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** The test binder's input. */
    @Autowired
    private InputDestination input;

    /** The store the outcome is read from. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearTrips() {

        TripRows.clear(dataSource);
    }

    @Test
    void shouldStoreTheTripWithItsLegsUnderTheTenantTheMessageNames() {

        send(TripRows.body(TripRows.TRIP), ACME);

        await().atMost(TIMEOUT).untilAsserted(() -> {

            assertThat(TripRows.tripsOf(dataSource, ACME)).containsExactly(TripRows.TRIP);
            assertThat(TripRows.stopsOf(dataSource, ACME)).containsExactly(TripRows.SECOND_STOP, TripRows.FIRST_STOP);
            assertThat(TripRows.legsOnTheirTrip(dataSource, ACME)).isEqualTo(2);
        });
        assertThat(TripRows.tripsOf(dataSource, GLOBEX)).isEmpty();
        assertThat(TripRows.stopsOf(dataSource, GLOBEX)).isEmpty();
    }

    private void send(final String body, final String tenant) {

        final EventMessage message = new EventMessage(EventType.CREATED, "Trip", "", body, Instant.now(), tenant);

        input.send(MessageBuilder.withPayload(message).build(), CREATE_BINDING);
    }
}
