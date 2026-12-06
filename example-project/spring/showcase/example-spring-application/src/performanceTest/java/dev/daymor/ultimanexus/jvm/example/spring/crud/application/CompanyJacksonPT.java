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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import tools.jackson.databind.json.JsonMapper;

import dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.JacksonSerializer;
import dev.daymor.ultimanexus.jvm.test.performance.jackson.AbstractJacksonSerializeBenchmark;

/**
 * JMH performance benchmark measuring
 * {@link JacksonSerializer} throughput for serialization and
 * deserialization of small JSON payloads representing company
 * data.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@State(Scope.Benchmark)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
public class CompanyJacksonPT extends AbstractJacksonSerializeBenchmark {

    /** JSON for deserialization benchmarks. */
    private static final String SMALL_JSON = "{\"name\":\"BenchCo\",\"status\":\"ACTIVE\"}";

    /** The serializer under test. */
    private JacksonSerializer serializer;

    /**
     * Sets up the Jackson serializer.
     */
    @Setup(Level.Trial)
    public void setUp() {

        serializer = new JacksonSerializer(JsonMapper.builder().build());
    }

    @Override
    public JacksonSerializer getSerializer() {

        return serializer;
    }

    @Override
    public Object createSmallObject() {

        return Map.of("name", "BenchCo", "status", "ACTIVE");
    }

    @Override
    public String getSmallJson() {

        return SMALL_JSON;
    }

    @Override
    public Class<?> getSmallObjectType() {

        return Map.class;
    }
}
