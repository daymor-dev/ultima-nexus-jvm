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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.test.functional.spring.events.FTEventRecorder;

/**
 * Verifies {@code @Events} publishing for a message-driven entity that
 * persists: a save, an update and a delete command each fire the matching
 * lifecycle event after their transaction commits.
 *
 * <p>
 * This is the messaging peer of the HTTP {@code FTEventsTest}. The commands
 * arrive through the test binder instead of the generated controller, and the
 * framework-generic {@link FTEventRecorder} — bound to {@code AFTER_COMMIT} —
 * records each event, so a recorded event proves the change committed. The
 * update and delete target the row the save persisted, read back from the
 * table because a message-driven entity exposes no read endpoint.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(properties = "spring.cloud.function.definition=bulletinSave;bulletinUpdate;bulletinDelete")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class, EventRecorderTestConfig.class
 * })
 * class BulletinMessagingFT implements FTMessagingWriteTest, FTMessagingEventsTest {
 *     // template hooks from MessagingTestHarness + getEventRecorder()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTEventRecorder
 * @since  0.9.0
 */
public interface FTMessagingEventsTest extends MessagingTestHarness {

    /** The save consumer operation suffix. */
    String SAVE_COMMAND = "Save";

    /** The update consumer operation suffix. */
    String UPDATE_COMMAND = "Update";

    /** The delete consumer operation suffix. */
    String DELETE_COMMAND = "Delete";

    /** Seconds to await an after-commit delivery before failing. */
    long EVENT_AWAIT_SECONDS = 15L;

    /**
     * Returns the recorder capturing after-commit events. The generator supplies
     * the accessor over the autowired bean.
     *
     * @return the after-commit event recorder
     */
    FTEventRecorder getEventRecorder();

    /**
     * Returns a valid serialized entity payload for an update message.
     *
     * <p>
     * The payload is the full replacement model, id included, exactly as an
     * {@code Updated} event publishes it: the consumer refuses an update whose
     * payload carries no id or another id than the message's target.
     * </p>
     *
     * @param  id the target id the message carries
     * @return    a valid update payload carrying {@code id}
     */
    String getUpdatePayload(String id);

    /**
     * Clears the recorder before each test so one command's events are isolated.
     */
    @BeforeEach
    default void clearMessagingEvents() {

        getEventRecorder().clear();
    }

    /**
     * Sends a save, an update and a delete command and asserts each publishes its
     * matching event after commit.
     *
     * @throws InterruptedException if awaiting a delivery is interrupted
     */
    @Test
    @DisplayName("A save, update and delete message each publish their matching event after commit")
    default void shouldPublishLifecycleEventsAfterCommitWhenCommandsReceived() throws InterruptedException {

        sendMessage(EventType.CREATED, SAVE_COMMAND, "", getSavePayload());
        final @Nullable EventType created = awaitEvent(EventType.CREATED);
        final String id = Objects.toString(firstId(), "");

        sendMessage(EventType.UPDATED, UPDATE_COMMAND, id, getUpdatePayload(id));
        final @Nullable EventType updated = awaitEvent(EventType.UPDATED);

        sendMessage(EventType.DELETED, DELETE_COMMAND, id, "");
        final @Nullable EventType deleted = awaitEvent(EventType.DELETED);

        Assertions.assertTrue(
            created == EventType.CREATED && updated == EventType.UPDATED && deleted == EventType.DELETED,
            () -> "lifecycle events mismatched for row "
                + id
                + ": created="
                + created
                + " updated="
                + updated
                + " deleted="
                + deleted);
    }

    private @Nullable EventType awaitEvent(final EventType expected) throws InterruptedException {

        return getEventRecorder().awaitNext(expected, EVENT_AWAIT_SECONDS, TimeUnit.SECONDS);
    }
}
