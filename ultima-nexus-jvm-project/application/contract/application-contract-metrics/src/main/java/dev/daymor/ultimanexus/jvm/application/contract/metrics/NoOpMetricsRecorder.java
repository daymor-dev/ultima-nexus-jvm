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

package dev.daymor.ultimanexus.jvm.application.contract.metrics;

import java.time.Duration;
import java.util.List;

/**
 * No-op {@link MetricsRecorder} used as the fallback when no metrics
 * backend is wired, so any module can inject a recorder and call it
 * unconditionally — without branching on nullability or depending on
 * the Micrometer infrastructure — in a deployment that does not want
 * metrics.
 *
 * {@snippet :
 *
 * MetricsRecorder recorder = new NoOpMetricsRecorder();
 * }
 *
 * @author Malcolm Rozé
 * @see    MetricsRecorder
 * @since  0.9.0
 */
public final class NoOpMetricsRecorder implements MetricsRecorder {

    @Override
    public void increment(final String name, final List<MetricTag> tags) {

        // no-op: no metrics backend present
    }

    @Override
    public void increment(final String name, final double amount, final List<MetricTag> tags) {

        // no-op: no metrics backend present
    }

    @Override
    public void record(final String name, final Duration duration, final List<MetricTag> tags) {

        // no-op: no metrics backend present
    }

    @Override
    public void summary(final String name, final double value, final List<MetricTag> tags) {

        // no-op: no metrics backend present
    }
}
