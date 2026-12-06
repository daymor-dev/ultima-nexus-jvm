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
 * Verifies the {@code @BatchLoad} database-load job of an entity: the trigger
 * launches the job off the request thread, the run pages every row of the
 * source query into the entity's collection, and the collection grows by
 * exactly the rows the run wrote.
 *
 * <p>
 * The suite reads the collection's stored total, triggers
 * {@code POST {basePath}/batch/{loadJob}}, awaits the run completing, then
 * reads the total again. A load that writes nothing proves nothing — an empty
 * source would pass every other assertion — so the run must write at least one
 * row: the application seeds the rows its source query selects.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class ConsignmentFT implements FTBatchLoadTest {
 *
 *     @Override
 *     public String getLoadJobPath() {
 *
 *         return "consignmentload";
 *     }
 *
 *     @Override
 *     public String getStoredCountPath() {
 *
 *         return "$.totalElementsOrNull";
 *     }
 *
 *     // ... getBasePath(), requestClient(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTBatchLoadTest extends FTTestBase {

    /**
     * Returns the load job's path segment appended after
     * {@code {basePath}/batch/} (e.g. {@code "consignmentload"}).
     *
     * @return the load job path segment
     */
    String getLoadJobPath();

    /**
     * Returns the JSON path of the collection's total row count under
     * {@code ?total=true}.
     *
     * @return the total-count JSON path, for example
     *         {@code "$.totalElementsOrNull"}
     */
    String getStoredCountPath();

    /**
     * Asserts a load run completes, writes at least one row, and grows the
     * collection by exactly the rows it wrote.
     */
    @Test
    @DisplayName("A database batch load completes and stores every row its source query selects")
    default void shouldStoreEverySourceRowWhenLoadRuns() {

        final long storedBefore = BatchJobRuns.storedCount(requestClient(), getBasePath(), getStoredCountPath());

        final String location = BatchJobRuns.trigger(requestClient(), getBasePath(), getLoadJobPath());
        final long written = BatchJobRuns.awaitCompleted(requestClient(), location);

        final long storedAfter = BatchJobRuns.storedCount(requestClient(), getBasePath(), getStoredCountPath());

        // Positive first: an empty source would make "wrote as many as were stored" pass vacuously.
        assertThat(written)
            .as("the load job wrote %d rows; the collection went from %d to %d", written, storedBefore, storedAfter)
            .isPositive()
            .isEqualTo(storedAfter - storedBefore);
    }
}
