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

package dev.daymor.ultimanexus.jvm.example.spring.crud.restrictedfield;

import java.time.Duration;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves {@code @OwnedBy} holds for broker messages: the principal the consumers act as owns what it files and
 * reaches only the timesheets it owns.
 *
 * <p>
 * A message carries no signed-in user, so the owner comes from the configured consumer principal. Each refusal is
 * paired with an admitted message of the same kind that the test waits for first, so the quiet period that follows a
 * refusal cannot elapse before the consumer has processed anything: the broker delivers one binding's messages in
 * order, and a refusal alone would also pass if no message were ever consumed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=timesheetSave,timesheetUpdate,timesheetDelete")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
@ActiveProfiles("test")
class TimesheetMessagingOwnershipFT {

    /** The generated save consumer's binding, which the test binder also uses as its destination. */
    private static final String SAVE = "timesheetSave-in-0";

    /** The generated update consumer's binding. */
    private static final String UPDATE = "timesheetUpdate-in-0";

    /** The generated delete consumer's binding. */
    private static final String DELETE = "timesheetDelete-in-0";

    /** Maximum wait for the consumer to write. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** How long a refused message is watched for a change that must never appear. */
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(3);

    /** The test binder's input. */
    @Autowired
    private InputDestination input;

    /** The store the outcome is read from. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearTimesheets() {

        TimesheetWrites.clear(dataSource);
    }

    @Test
    void shouldFileOwnerLessTimesheetAsTheConsumersOwn() {

        send(EventType.CREATED, "", TimesheetWrites.body(TimesheetWrites.WEEK, null), SAVE);

        await().atMost(TIMEOUT)
            .untilAsserted(
                () -> assertThat(TimesheetWrites.owners(dataSource)).containsExactly(TimesheetWrites.IMPORTER));
    }

    @Test
    void shouldRefuseFilingTimesheetOwnedBySomebodyElse() {

        send(EventType.CREATED, "", TimesheetWrites.body(TimesheetWrites.WEEK, TimesheetWrites.SOMEBODY_ELSE), SAVE);
        send(EventType.CREATED, "", TimesheetWrites.body(TimesheetWrites.WEEK, TimesheetWrites.IMPORTER), SAVE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(TimesheetWrites.owners(dataSource)).isNotEmpty());
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(
                () -> assertThat(TimesheetWrites.owners(dataSource)).containsExactly(TimesheetWrites.IMPORTER));
    }

    @Test
    void shouldUpdateOnlyTheConsumersOwnTimesheet() {

        final UUID mine = TimesheetWrites.seed(dataSource, TimesheetWrites.IMPORTER);
        final UUID theirs = TimesheetWrites.seed(dataSource, TimesheetWrites.SOMEBODY_ELSE);

        send(EventType.UPDATED, theirs.toString(), TimesheetWrites.bodyOf(theirs, TimesheetWrites.UPDATED_WEEK),
            UPDATE);
        send(EventType.UPDATED, mine.toString(), TimesheetWrites.bodyOf(mine, TimesheetWrites.UPDATED_WEEK), UPDATE);

        await().atMost(TIMEOUT)
            .untilAsserted(
                () -> assertThat(TimesheetWrites.weekOf(dataSource, mine)).isEqualTo(TimesheetWrites.UPDATED_WEEK));
        assertThat(TimesheetWrites.weekOf(dataSource, theirs)).isEqualTo(TimesheetWrites.WEEK);
    }

    @Test
    void shouldDeleteOnlyTheConsumersOwnTimesheet() {

        final UUID mine = TimesheetWrites.seed(dataSource, TimesheetWrites.IMPORTER);
        final UUID theirs = TimesheetWrites.seed(dataSource, TimesheetWrites.SOMEBODY_ELSE);

        send(EventType.DELETED, theirs.toString(), "", DELETE);
        send(EventType.DELETED, mine.toString(), "", DELETE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(TimesheetWrites.weekOf(dataSource, mine)).isNull());
        assertThat(TimesheetWrites.weekOf(dataSource, theirs)).isEqualTo(TimesheetWrites.WEEK);
    }

    private void send(final EventType type, final String id, final String body, final String destination) {

        TimesheetWrites.send(input, type, id, body, destination);
    }
}
