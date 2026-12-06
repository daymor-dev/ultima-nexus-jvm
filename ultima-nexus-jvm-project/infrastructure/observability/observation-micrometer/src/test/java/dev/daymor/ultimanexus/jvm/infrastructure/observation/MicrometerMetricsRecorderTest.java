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

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MicrometerMetricsRecorder}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MicrometerMetricsRecorderTest {

    /** Sample metric name. */
    private static final String COUNTER = "ultima-nexus.operation.count";

    /** Sample timer name. */
    private static final String TIMER = "ultima-nexus.operation.async.duration";

    /** Sample summary name. */
    private static final String SUMMARY = "ultima-nexus.operation.bulk.size";

    /** Entity dimension key. */
    private static final String ENTITY_KEY = "entity";

    /** Entity dimension value. */
    private static final String ENTITY_VALUE = "company";

    /** Amount added in the by-amount increment case. */
    private static final double AMOUNT = 5.0;

    /** Recorded duration in milliseconds. */
    private static final long DURATION_MILLIS = 42L;

    /** Recorded summary sample. */
    private static final double BATCH_SIZE = 250.0;

    /** Dimensions attached to each measurement. */
    private static final List<MetricTag> TAGS
        = List.of(MetricTag.of(ENTITY_KEY, ENTITY_VALUE), MetricTag.of("operation", "save"));

    /** Live in-memory registry the recorder writes to. */
    private final MeterRegistry registry = new SimpleMeterRegistry();

    /** The recorder under test. */
    private final MetricsRecorder recorder = new MicrometerMetricsRecorder(this.registry);

    @Test
    void shouldIncrementCounterByOneWhenIncremented() {

        this.recorder.increment(COUNTER, TAGS);

        assertThat(this.registry.get(COUNTER).tag(ENTITY_KEY, ENTITY_VALUE).counter().count()).isEqualTo(1.0);
    }

    @Test
    void shouldIncrementCounterByAmountWhenAmountGiven() {

        this.recorder.increment(COUNTER, AMOUNT, TAGS);

        assertThat(this.registry.get(COUNTER).counter().count()).isEqualTo(AMOUNT);
    }

    @Test
    void shouldRecordTimerSampleWhenDurationGiven() {

        this.recorder.record(TIMER, Duration.ofMillis(DURATION_MILLIS), TAGS);

        assertThat(this.registry.get(TIMER).timer().count()).isEqualTo(1L);
    }

    @Test
    void shouldRecordSummarySampleWhenValueGiven() {

        this.recorder.summary(SUMMARY, BATCH_SIZE, TAGS);

        assertThat(this.registry.get(SUMMARY).summary().totalAmount()).isEqualTo(BATCH_SIZE);
    }
}
