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
 * Proves a consumed message is stored under the tenant it names: the consumer binds the message's tenant for the
 * write, so each tenant's booking lands in its own partition of the table.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=bookingSave")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class BookingMessagingTenantFT {

    /** The generated save consumer's binding, which the test binder also uses as its destination. */
    private static final String SAVE_BINDING = "bookingSave-in-0";

    /** Maximum wait for the consumer to write. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** The test binder's input. */
    @Autowired
    private InputDestination input;

    /** The store the outcome is read from. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearBookings() {

        BookingRows.clear(dataSource);
    }

    @Test
    void shouldStoreTheBookingUnderTheTenantTheMessageNames() {

        save(BookingRows.ACME_GUEST, BookingRows.ACME);
        save(BookingRows.GLOBEX_GUEST, BookingRows.GLOBEX);

        await().atMost(TIMEOUT).untilAsserted(() -> {

            assertThat(BookingRows.guestsOf(dataSource, BookingRows.ACME)).containsExactly(BookingRows.ACME_GUEST);
            assertThat(BookingRows.guestsOf(dataSource, BookingRows.GLOBEX)).containsExactly(BookingRows.GLOBEX_GUEST);
        });
    }

    private void save(final String guest, final String tenant) {

        final EventMessage message = new EventMessage(EventType.CREATED, "Booking", "", "{\"guest\":\"" + guest + "\"}",
            Instant.now(), tenant);

        input.send(MessageBuilder.withPayload(message).build(), SAVE_BINDING);
    }
}
