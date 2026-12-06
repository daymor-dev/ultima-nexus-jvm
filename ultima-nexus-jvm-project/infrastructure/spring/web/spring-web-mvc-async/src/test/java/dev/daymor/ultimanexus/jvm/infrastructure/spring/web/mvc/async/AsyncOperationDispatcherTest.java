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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJob;
import dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJobStatus;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.OperationMetricNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AsyncOperationDispatcher} verifying the job-state
 * transitions on success and failure, against a real
 * {@link InMemoryAsyncJobStore}, and the job-duration metric.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AsyncOperationDispatcherTest {

    /** A non-blank id used across the success-path assertions. */
    private static final UUID JOB_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    /** The result the success-path operation returns. */
    private static final String RESULT = "done";

    /** The message the failure-path operation throws. */
    private static final String ERROR = "boom";

    /** Bounded store size used across the cases. */
    private static final int STORE_SIZE = 16;

    /** Outcome tag key asserted on the recorded duration metric. */
    private static final String OUTCOME = "outcome";

    /** Recorder capturing the duration measurements the dispatcher emits. */
    private final RecordingMetricsRecorder metrics = new RecordingMetricsRecorder();

    @Test
    void shouldRecordSucceededWithResultOnSuccess() {

        // Arrange
        final InMemoryAsyncJobStore store = new InMemoryAsyncJobStore(STORE_SIZE);
        final AsyncOperationDispatcher dispatcher = new AsyncOperationDispatcher(store, this.metrics);

        // Act
        dispatcher.dispatch(JOB_ID, () -> RESULT);

        // Assert
        final AsyncJob job = store.find(JOB_ID).orElseThrow();
        assertThat(job.status()).isEqualTo(AsyncJobStatus.SUCCEEDED);
        assertThat(job.result()).isEqualTo(RESULT);
        assertThat(job.error()).isNull();
    }

    @Test
    void shouldRecordSuccessDurationOnSuccess() {

        // Arrange
        final InMemoryAsyncJobStore store = new InMemoryAsyncJobStore(STORE_SIZE);
        final AsyncOperationDispatcher dispatcher = new AsyncOperationDispatcher(store, this.metrics);

        // Act
        dispatcher.dispatch(JOB_ID, () -> RESULT);

        // Assert
        assertThat(this.metrics.names).containsExactly(OperationMetricNames.ASYNC_JOB_DURATION);
        assertThat(this.metrics.tags.getFirst()).containsExactly(MetricTag.of(OUTCOME, "success"));
    }

    @Test
    void shouldRecordFailedWithMessageWhenOperationThrows() {

        // Arrange
        final InMemoryAsyncJobStore store = new InMemoryAsyncJobStore(STORE_SIZE);
        final AsyncOperationDispatcher dispatcher = new AsyncOperationDispatcher(store, this.metrics);

        // Act
        dispatcher.dispatch(JOB_ID, () -> {

            throw new IllegalStateException(ERROR);
        });

        // Assert
        final AsyncJob job = store.find(JOB_ID).orElseThrow();
        assertThat(job.status()).isEqualTo(AsyncJobStatus.FAILED);
        assertThat(job.error()).isEqualTo(ERROR);
        assertThat(job.result()).isNull();
    }

    @Test
    void shouldRecordFailureDurationWhenOperationThrows() {

        // Arrange
        final InMemoryAsyncJobStore store = new InMemoryAsyncJobStore(STORE_SIZE);
        final AsyncOperationDispatcher dispatcher = new AsyncOperationDispatcher(store, this.metrics);

        // Act
        dispatcher.dispatch(JOB_ID, () -> {

            throw new IllegalStateException(ERROR);
        });

        // Assert
        assertThat(this.metrics.names).containsExactly(OperationMetricNames.ASYNC_JOB_DURATION);
        assertThat(this.metrics.tags.getFirst()).containsExactly(MetricTag.of(OUTCOME, "failure"));
    }

    @Test
    void shouldReturnEmptyForUnknownJob() {

        final InMemoryAsyncJobStore store = new InMemoryAsyncJobStore(STORE_SIZE);

        assertThat(store.find(UUID.fromString("22222222-2222-2222-2222-222222222222"))).isEmpty();
    }

    /** Test double capturing the timer measurements the dispatcher records. */
    private static final class RecordingMetricsRecorder implements MetricsRecorder {

        /** Names of the metrics recorded, in order. */
        private final List<String> names = new ArrayList<>();

        /** Tag lists of the metrics recorded, in order. */
        private final List<List<MetricTag>> tags = new ArrayList<>();

        @Override
        public void increment(final String name, final List<MetricTag> recordedTags) {

            // not exercised by the dispatcher
        }

        @Override
        public void increment(final String name, final double amount, final List<MetricTag> recordedTags) {

            // not exercised by the dispatcher
        }

        @Override
        public void record(final String name, final Duration duration, final List<MetricTag> recordedTags) {

            names.add(name);
            tags.add(recordedTags);
        }

        @Override
        public void summary(final String name, final double value, final List<MetricTag> recordedTags) {

            // not exercised by the dispatcher
        }
    }
}
