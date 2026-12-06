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
 * Verifies a {@code @BatchJob} custom job of an entity: the trigger launches
 * the chunk step built around the application's own reader and writer beans,
 * and the run completes having handed items to the writer.
 *
 * <p>
 * What the application's writer does with an item is its own concern, so the
 * suite asserts what every custom job shares: the generated trigger resolves
 * the named job, the step reaches the application-supplied beans, and the run
 * completes having written at least one item — a run that writes nothing would
 * pass without ever reaching the writer.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class TariffFT implements FTBatchCustomJobTest {
 *
 *     @Override
 *     public String getCustomJobPath() {
 *
 *         return "tariffrefresh";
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
public interface FTBatchCustomJobTest extends FTTestBase {

    /**
     * Returns the custom job's path segment appended after
     * {@code {basePath}/batch/} — the job name in lower case (e.g.
     * {@code "tariffrefresh"}).
     *
     * @return the custom job path segment
     */
    String getCustomJobPath();

    /**
     * Asserts a custom job run completes having written at least one item.
     */
    @Test
    @DisplayName("A custom batch job completes and hands its items to the application's writer")
    default void shouldWriteItemsWhenCustomJobRuns() {

        final String location = BatchJobRuns.trigger(requestClient(), getBasePath(), getCustomJobPath());
        final long written = BatchJobRuns.awaitCompleted(requestClient(), location);

        assertThat(written).as("the custom job " + getCustomJobPath() + " completed without writing an item")
            .isPositive();
    }
}
