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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link DslJsonSerializer} verifying
 * round-trip fidelity with complex objects and thread safety
 * of the {@link ThreadLocal} writer cache.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("unchecked")
class DslJsonSerializerIT {

    /** Key used for the name field in test maps. */
    private static final String NAME_KEY = "name";

    /** Key used for the active field in test maps. */
    private static final String ACTIVE_KEY = "active";

    /** Test value for the name field. */
    private static final String ACME = "Acme";

    /** Key used for the label field in test maps. */
    private static final String LABEL_KEY = "label";

    /** Test value for the label field. */
    private static final String TEST_LABEL = "test";

    /** Key used for the city field in test maps. */
    private static final String CITY_KEY = "city";

    /** Test value for the city field. */
    private static final String PARIS = "Paris";

    /** Key used for the address field in test maps. */
    private static final String ADDRESS_KEY = "address";

    /** First element in list round-trip tests. */
    private static final String ALPHA = "alpha";

    /** Second element in list round-trip tests. */
    private static final String BETA = "beta";

    /** Third element in list round-trip tests. */
    private static final String GAMMA = "gamma";

    /** Thread count for concurrency tests. */
    private static final int THREAD_COUNT = 8;

    /** Iterations per thread in concurrency tests. */
    private static final int ITERATIONS_PER_THREAD = 50;

    /** The serializer under test. */
    private DslJsonSerializer serializer;

    @BeforeEach
    void setUp() {

        serializer = new DslJsonSerializer();
    }

    @Test
    @DisplayName("Should round-trip a map through byte array")
    void shouldRoundTripMapThroughByteArray() {

        // Arrange
        final Map<String, Object> original = Map.of(NAME_KEY, ACME, ACTIVE_KEY, true);

        // Act
        final byte[] json = serializer.serialize(original);
        final Map<String, Object> result = serializer.deserialize(json, Map.class);

        // Assert
        assertThat(result).containsEntry(NAME_KEY, ACME).containsEntry(ACTIVE_KEY, true);
    }

    @Test
    @DisplayName("Should round-trip a map through streams")
    void shouldRoundTripMapThroughStreams() {

        // Arrange
        final Map<String, Object> original = Map.of(LABEL_KEY, TEST_LABEL, "count", 1);
        final ByteArrayOutputStream os = new ByteArrayOutputStream();

        // Act
        serializer.serialize(original, os);
        final Map<String, Object> result
            = serializer.deserialize(new ByteArrayInputStream(os.toByteArray()), Map.class);

        // Assert
        assertThat(result).containsEntry(LABEL_KEY, TEST_LABEL);
    }

    @Test
    @DisplayName("Should round-trip nested map structure")
    void shouldRoundTripNestedMapStructure() {

        // Arrange
        final Map<String, Object> address = Map.of(CITY_KEY, PARIS);
        final Map<String, Object> original = Map.of(NAME_KEY, "HQ", ADDRESS_KEY, address);

        // Act
        final byte[] json = serializer.serialize(original);
        final Map<String, Object> result = serializer.deserialize(json, Map.class);

        // Assert
        assertThat(result).containsEntry(NAME_KEY, "HQ");
        final Map<String, Object> addr = (Map<String, Object>) result.get(ADDRESS_KEY);
        assertThat(addr).containsEntry(CITY_KEY, PARIS);
    }

    @Test
    @DisplayName("Should round-trip a list")
    void shouldRoundTripList() {

        // Arrange
        final List<String> original = List.of(ALPHA, BETA, GAMMA);

        // Act
        final byte[] json = serializer.serialize(original);
        final String jsonStr = new String(json, StandardCharsets.UTF_8);

        // Assert
        assertThat(jsonStr).contains(ALPHA, BETA, GAMMA);
    }

    @Test
    @DisplayName("Should serialize concurrently without corruption")
    void shouldSerializeConcurrentlyWithoutCorruption() throws InterruptedException {

        // Arrange
        final CountDownLatch startLatch = new CountDownLatch(1);
        final CountDownLatch doneLatch = new CountDownLatch(THREAD_COUNT);
        final List<String> results = new CopyOnWriteArrayList<>();

        // Act
        try (ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT)) {

            for (int t = 0; t < THREAD_COUNT; t++) {

                final int threadIndex = t;
                executor.execute(() -> runConcurrentRoundTrips(threadIndex, startLatch, doneLatch, results));
            }

            startLatch.countDown();
            doneLatch.await();
        }

        // Assert
        assertThat(results).hasSize(THREAD_COUNT * ITERATIONS_PER_THREAD);
    }

    private void runConcurrentRoundTrips(
        final int threadIndex, final CountDownLatch startLatch, final CountDownLatch doneLatch,
        final List<String> results) {

        try {

            startLatch.await();
        } catch (final InterruptedException e) {

            Thread.currentThread().interrupt();
            doneLatch.countDown();
            return;
        }

        for (int i = 0; i < ITERATIONS_PER_THREAD; i++) {

            final String expected = "Thread-" + threadIndex + "-" + i;
            final Map<String, Object> data = Map.of(NAME_KEY, expected);
            final byte[] json = serializer.serialize(data);
            final Map<String, Object> result = serializer.deserialize(json, Map.class);

            if (expected.equals(result.get(NAME_KEY))) {

                results.add(expected);
            }
        }
        doneLatch.countDown();
    }
}
