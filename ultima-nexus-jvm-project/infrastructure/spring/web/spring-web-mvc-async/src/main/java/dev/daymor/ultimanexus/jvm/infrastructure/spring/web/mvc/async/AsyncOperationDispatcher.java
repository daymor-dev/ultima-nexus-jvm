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
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.scheduling.annotation.Async;

import dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJob;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.OperationMetricNames;

/**
 * Runs an asynchronous operation on the framework's managed virtual-thread
 * executor, tracking its lifecycle in the {@link AsyncJobStore}.
 *
 * <p>
 * A generated async controller method registers a
 * {@link AsyncJob#pending(UUID) pending} job, hands the operation's
 * invocation to {@link #dispatch(UUID, Supplier)}, and returns
 * {@code 202 Accepted} immediately. This bean's method is annotated
 * {@code @Async} with the {@code ultimaNexusEventExecutor} qualifier — the
 * same virtual-thread executor (with MDC and tenant propagation) the
 * framework uses for asynchronous events — so the operation runs off the
 * request thread. The job moves to {@code RUNNING}, then to
 * {@code SUCCEEDED} carrying the result or {@code FAILED} carrying the
 * error message. The operation is supplied as a bare {@link Supplier}, so
 * the same dispatcher serves business actions and long-running CRUD or bulk
 * operations alike.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AsyncJobStore
 * @since  0.9.0
 */
public class AsyncOperationDispatcher {

    /** The bean name of the framework's managed virtual-thread executor. */
    public static final String EXECUTOR = "ultimaNexusEventExecutor";

    /** Outcome tag value when the job completed without error. */
    private static final String OUTCOME_SUCCESS = "success";

    /** Outcome tag value when the job failed. */
    private static final String OUTCOME_FAILURE = "failure";

    /** The store tracking job lifecycle state. */
    private final AsyncJobStore store;

    /** Records the wall-clock duration of each completed job. */
    private final MetricsRecorder metrics;

    /**
     * Creates a dispatcher writing job state to the given store and
     * recording job durations through the given recorder.
     *
     * @param store   the job store.
     * @param metrics the recorder for the async-job duration timer.
     */
    public AsyncOperationDispatcher(final AsyncJobStore store, final MetricsRecorder metrics) {

        this.store = store;
        this.metrics = metrics;
    }

    /**
     * Runs the operation asynchronously, updating the job's state from
     * {@code RUNNING} to {@code SUCCEEDED} or {@code FAILED}.
     *
     * @param jobId     the identifier of the already-registered pending job.
     * @param operation the operation invocation producing the result.
     */
    @Async(EXECUTOR)
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public void dispatch(final UUID jobId, final Supplier<?> operation) {

        store.save(AsyncJob.pending(jobId).running());
        final long startNanos = System.nanoTime();

        try {

            store.save(AsyncJob.pending(jobId).succeeded(operation.get()));
            recordDuration(startNanos, OUTCOME_SUCCESS);
        } catch (final Exception exception) {

            store.save(AsyncJob.pending(jobId).failed(messageOf(exception)));
            recordDuration(startNanos, OUTCOME_FAILURE);
        }
    }

    private void recordDuration(final long startNanos, final String outcome) {

        metrics.record(OperationMetricNames.ASYNC_JOB_DURATION, Duration.ofNanos(System.nanoTime() - startNanos),
            List.of(MetricTag.of("outcome", outcome)));
    }

    private static String messageOf(final Exception exception) {

        final String message = exception.getMessage();

        if (message == null) {

            return exception.getClass().getSimpleName();
        }
        return message;
    }
}
