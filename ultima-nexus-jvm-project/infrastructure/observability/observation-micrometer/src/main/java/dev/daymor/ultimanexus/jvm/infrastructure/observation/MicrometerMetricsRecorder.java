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

package dev.daymor.ultimanexus.jvm.infrastructure.observation;

import java.time.Duration;
import java.util.List;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Timer;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;

/**
 * Micrometer-backed implementation of the framework's vendor-neutral
 * {@link MetricsRecorder} port.
 *
 * <p>
 * Each call maps the neutral {@link MetricTag} dimensions onto
 * Micrometer {@link Tag}s and routes the measurement to the
 * application's {@link MeterRegistry}, so the per-operation business
 * metrics the generated stack emits land in whatever backend the
 * registry exports to (Prometheus, OTLP, ...). The Micrometer types
 * stay confined to this infrastructure class; generated code and
 * application code see only the neutral contract.
 * </p>
 *
 * {@snippet :
 *
 * MeterRegistry registry = injectedBean;
 *
 * MetricsRecorder recorder = new MicrometerMetricsRecorder(registry);
 * }
 *
 * @author Malcolm Rozé
 * @see    MetricsRecorder
 * @see    MeterRegistry
 * @since  0.9.0
 */
public final class MicrometerMetricsRecorder implements MetricsRecorder {

    /** The registry every measurement is routed through. */
    private final MeterRegistry registry;

    /**
     * Creates the recorder wired to the application's meter registry.
     *
     * @param registry the Micrometer meter registry.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "MeterRegistry is an injected singleton shared bean, not encapsulated state.")
    public MicrometerMetricsRecorder(final MeterRegistry registry) {

        this.registry = registry;
    }

    @Override
    public void increment(final String name, final List<MetricTag> tags) {

        registry.counter(name, toTags(tags)).increment();
    }

    @Override
    public void increment(final String name, final double amount, final List<MetricTag> tags) {

        registry.counter(name, toTags(tags)).increment(amount);
    }

    @Override
    public void record(final String name, final Duration duration, final List<MetricTag> tags) {

        Timer.builder(name).tags(toTags(tags)).register(registry).record(duration);
    }

    @Override
    public void summary(final String name, final double value, final List<MetricTag> tags) {

        DistributionSummary.builder(name).tags(toTags(tags)).register(registry).record(value);
    }

    private static List<Tag> toTags(final List<MetricTag> tags) {

        return tags.stream().<Tag>map(tag -> Tag.of(tag.key(), tag.value())).toList();
    }
}
