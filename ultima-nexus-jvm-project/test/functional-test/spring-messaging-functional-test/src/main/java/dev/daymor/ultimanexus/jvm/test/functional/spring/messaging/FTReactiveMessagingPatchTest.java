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

import java.time.Duration;
import java.util.Objects;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Verifies the reactive message-driven partial update: a patch command merges a partial body into the persisted row -
 * the non-blocking peer of {@link FTMessagingPatchTest}.
 *
 * <p>
 * The framework generates a {@code {prefix}Patch} {@code Function<Flux<Message>, Mono<Void>>} when a
 * {@code @ExposeReactiveMessaging} entity carries the patch operation. It rebuilds a partial model from the message
 * payload and applies it as a merge patch, so the payload is a partial entity body, not an RFC 6902 document. A
 * reactive function swallows a refused message instead of failing the sender, so, unlike the blocking suite, this one
 * proves the command by its effect: it seeds a row over the save function, sends a patch changing one text column and
 * waits for the row to carry the new value, which a patch that was refused or never applied cannot produce.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(properties = "spring.cloud.function.definition=telemetrySave;telemetryPatch")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
 * })
 * class TelemetryMessagingFT implements FTReactiveMessagingPatchTest {
 *     // template hooks from ReactiveMessagingTestHarness + getMessagingPatchBody + getMessagingMutatedValue
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveMessagingTestHarness
 * @see    FTMessagingPatchTest
 * @since  0.9.0
 */
public interface FTReactiveMessagingPatchTest extends ReactiveMessagingTestHarness {

    /** The save function operation suffix used to seed the target row. */
    String PATCH_SEED_OPERATION = "Save";

    /** The patch function operation suffix. */
    String PATCH_OPERATION = "Patch";

    /** Maximum wait for a function to process a message. */
    Duration PATCH_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Returns the partial body of a patch message: it names one text column of the row seeded from
     * {@link #getSavePayload()} and nothing else, and changes it to {@link #getMessagingMutatedValue()}.
     *
     * @return a partial patch body
     */
    String getMessagingPatchBody();

    /**
     * Returns the value the patch writes, which the seeded row does not carry.
     *
     * @return the text the patched row must contain
     */
    String getMessagingMutatedValue();

    /**
     * Seeds a row, sends a patch command and awaits the merged value in the same row.
     */
    @Test
    @DisplayName("A reactive patch message merges into the persisted row")
    default void shouldMergeRowWhenReactivePatchMessageReceived() {

        final String id = seedRow();
        sendMessage(EventType.UPDATED, PATCH_OPERATION, id, getMessagingPatchBody());

        await().atMost(PATCH_TIMEOUT)
            .untilAsserted(() -> assertThat(rowText(id)).as("row after patch").contains(getMessagingMutatedValue()));
        Assertions.assertEquals(1L, rowCount(), "the patch message should change the row, not add or remove one");
    }

    private String seedRow() {

        sendMessage(EventType.CREATED, PATCH_SEED_OPERATION, "", getSavePayload());
        await().atMost(PATCH_TIMEOUT).untilAsserted(() -> assertThat(firstId()).as("seeded id").isNotNull());

        final String id = Objects.requireNonNull(firstId(), "the save function persisted no row");
        assertThat(rowText(id)).as("the seeded row must not carry the new value already")
            .doesNotContain(getMessagingMutatedValue());
        return id;
    }
}
