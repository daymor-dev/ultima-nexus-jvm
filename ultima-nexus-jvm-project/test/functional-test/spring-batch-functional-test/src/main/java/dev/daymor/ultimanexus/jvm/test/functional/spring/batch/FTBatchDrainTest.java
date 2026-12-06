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

package dev.daymor.ultimanexus.jvm.test.functional.spring.batch;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@code @BatchDrain} messaging-drain job of an entity: messages
 * published to the drained destination are ingested by one run, each becoming
 * a row of the entity's collection.
 *
 * <p>
 * The suite publishes {@link #DRAINED_MESSAGES} copies of
 * {@link #getDrainMessageBody()} through {@link #publishDrainMessage(String)},
 * triggers {@code POST {basePath}/batch/{drainJob}}, awaits the run
 * completing, and asserts it wrote exactly the published messages and the
 * collection grew by the same count. Publishing is broker-specific, so the
 * implementing test supplies it; the assertions hold for any broker.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import({
 *     PostgresContainerTestConfig.class, KafkaContainerTestConfig.class
 * })
 * class PalletFT implements FTBatchDrainTest {
 *
 *     @Autowired
 *     private KafkaTemplate<String, String> kafkaTemplate;
 *
 *     @Override
 *     public void publishDrainMessage(final String payload) {
 *
 *         kafkaTemplate.send("pallets", payload).join();
 *     }
 *
 *     // ... getDrainJobPath(), getDrainMessageBody(), getStoredCountPath(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTBatchDrainTest extends FTTestBase {

    /** The prefix of the failure messages naming the rows the drain wrote. */
    String DRAIN_WROTE = "the drain job wrote ";

    /** The number of messages the suite publishes before draining. */
    int DRAINED_MESSAGES = 3;

    /**
     * Returns the drain job's path segment appended after
     * {@code {basePath}/batch/} (e.g. {@code "palletdrain"}).
     *
     * @return the drain job path segment
     */
    String getDrainJobPath();

    /**
     * Returns the JSON payload of one drained message — a valid create body of
     * the entity.
     *
     * @return the message payload
     */
    String getDrainMessageBody();

    /**
     * Publishes one message to the drained destination and returns once the
     * broker acknowledged it.
     *
     * @param payload the message payload
     */
    void publishDrainMessage(String payload);

    /**
     * Returns the JSON path of the collection's total row count under
     * {@code ?total=true}.
     *
     * @return the total-count JSON path, for example
     *         {@code "$.totalElementsOrNull"}
     */
    String getStoredCountPath();

    /**
     * Asserts a drain run ingests every published message as one row.
     */
    @Test
    @DisplayName("A messaging batch drain completes and stores every message published to its destination")
    default void shouldStoreEveryPublishedMessageWhenDrainRuns() {

        final long storedBefore = BatchJobRuns.storedCount(requestClient(), getBasePath(), getStoredCountPath());

        for (int message = 0; message < DRAINED_MESSAGES; message++) {

            publishDrainMessage(getDrainMessageBody());
        }
        final String location = BatchJobRuns.trigger(requestClient(), getBasePath(), getDrainJobPath());
        final long written = BatchJobRuns.awaitCompleted(requestClient(), location);

        final long storedAfter = BatchJobRuns.storedCount(requestClient(), getBasePath(), getStoredCountPath());

        assertThat(written)
            .as(DRAIN_WROTE + "%d rows for %d published messages; the collection went from %d to %d", written,
                DRAINED_MESSAGES, storedBefore, storedAfter)
            .isEqualTo(DRAINED_MESSAGES)
            .isEqualTo(storedAfter - storedBefore);
    }
}
