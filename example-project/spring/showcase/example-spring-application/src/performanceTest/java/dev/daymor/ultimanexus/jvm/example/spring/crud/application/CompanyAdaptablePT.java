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

import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.test.performance.adapter.AbstractAdaptableBenchmark;

/**
 * JMH performance benchmark measuring the overhead of
 * {@link Adaptable} chain composition (single adapter, chained
 * input-process-output pipeline) compared to plain
 * {@link Function} invocations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@State(Scope.Benchmark)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
public class CompanyAdaptablePT extends AbstractAdaptableBenchmark {

    @Override
    public Adaptable<String, String, String> createSingleAdapter() {

        return Adaptable.from(String::toUpperCase);
    }

    @Override
    public Function<String, String> createFunction() {

        return String::toUpperCase;
    }

    @Override
    public Adaptable<String, String, String> createInputAdapter() {

        return Adaptable.from(String::trim);
    }

    @Override
    public Adaptable<String, String, String> createOutputAdapter() {

        return Adaptable.from(String::toUpperCase);
    }

    @Override
    public Function<String, String> createProcess() {

        return s -> s + "-processed";
    }
}
