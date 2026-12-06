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

package dev.daymor.ultimanexus.jvm.test.performance.jackson;

import dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.JacksonSerializer;

/**
 * Contract for Jackson serialization performance benchmarks.
 *
 * <p>
 * Defines the template methods that concrete benchmark classes
 * must implement to provide the {@link JacksonSerializer}, test
 * objects, and their JSON representations used by
 * {@link AbstractJacksonSerializeBenchmark} and
 * {@link AbstractJacksonDeserializeBenchmark}.
 * </p>
 *
 * <p>
 * Individual benchmarks can be selectively disabled by overriding
 * the corresponding {@code supports*()} method to return
 * {@code false}.
 * </p>
 *
 * {@snippet :
 * @State(Scope.Benchmark)
 * @Warmup(iterations = 3, time = 1)
 * @Measurement(iterations = 5, time = 1)
 * @Fork(1)
 * @BenchmarkMode(Mode.Throughput)
 * @OutputTimeUnit(TimeUnit.SECONDS)
 * public class MyJacksonPT extends AbstractJacksonSerializeBenchmark {
 *
 *     private JacksonSerializer serializer;
 *
 *     @Setup(Level.Trial)
 *     public void setUp() {
 *
 *         serializer = new JacksonSerializer(new ObjectMapper());
 *     }
 *
 *     @Override
 *     public JacksonSerializer getSerializer() {
 *
 *         return serializer;
 *     }
 *
 *     @Override
 *     public Object createSmallObject() {
 *
 *         return Map.of("name", "BenchCo");
 *     }
 *
 *     @Override
 *     public String getSmallJson() {
 *
 *         return "{\"name\":\"BenchCo\"}";
 *     }
 *
 *     @Override
 *     public Class<?> getSmallObjectType() {
 *
 *         return Map.class;
 *     }
 * }
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    AbstractJacksonSerializeBenchmark
 * @see    AbstractJacksonDeserializeBenchmark
 * @see    JacksonSerializer
 * @since  0.9.0
 */
public interface JacksonBenchmarkSpec {

    /**
     * Returns the {@link JacksonSerializer} instance to benchmark.
     *
     * @return The serializer under test.
     */
    JacksonSerializer getSerializer();

    /**
     * Creates a small object for serialization benchmarks.
     *
     * @return A new object to serialize.
     */
    Object createSmallObject();

    /**
     * Returns the JSON representation of the small object
     * for deserialization benchmarks.
     *
     * @return A JSON string matching
     *         {@link #createSmallObject()}.
     */
    String getSmallJson();

    /**
     * Returns the class of the small object for typed
     * deserialization.
     *
     * @return The class of the object returned by
     *         {@link #createSmallObject()}.
     */
    Class<?> getSmallObjectType();

    /**
     * Whether the serialization benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsSerialize() {

        return true;
    }

    /**
     * Whether the deserialization benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsDeserialize() {

        return true;
    }
}
