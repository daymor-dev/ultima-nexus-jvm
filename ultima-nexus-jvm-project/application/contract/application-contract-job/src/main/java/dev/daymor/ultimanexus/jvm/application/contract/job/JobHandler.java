/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Instant;

/**
 * Runs the jobs of one kind on the blocking stack.
 *
 * <p>
 * Declared as a bean; the worker finds every handler, claims the due jobs of
 * each one's kind up to its concurrency, and runs {@link #handle(Job)} on a
 * dedicated virtual thread — never on a request thread. Returning normally
 * records the job done; throwing records a failed attempt, retried on the
 * kind's schedule unless the failure is a {@link NonRetryableJobException}.
 * </p>
 *
 * <p>
 * A job runs <em>at least once</em>: an attempt interrupted by a restart, or
 * stopped at its deadline, runs again, so a handler must be safe to repeat —
 * write its result under a key it derives from the job, not append.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * public class ReportRenderer implements JobHandler {
 *
 *     @Override
 *     public JobDefinition definition() {
 *
 *         return JobDefinition.of("report.render").withDeadline(Duration.ofMinutes(2));
 *     }
 *
 *     @Override
 *     public void handle(final Job job) {
 *
 *         reports.render(UUID.fromString(job.key()));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobHandler
 * @since  0.9.0
 */
public interface JobHandler {

    /**
     * Returns how the jobs of this handler's kind are run.
     *
     * {@snippet :
     *
     * JobDefinition definition = handler.definition();
     * }
     *
     * @return the definition, read once when the worker starts.
     */
    JobDefinition definition();

    /**
     * Runs one attempt of one job.
     *
     * {@snippet :
     *
     * handler.handle(job);
     * }
     *
     * @param job the claimed job.
     */
    void handle(Job job);

    /**
     * Called when an attempt of a job of this kind failed and another will follow, so the entity it works on can
     * show that the work is being retried.
     *
     * <p>
     * The failed attempt and its retry date are already recorded when this runs. It runs on the thread of the
     * worker that recorded them, so it should be short; an exception it throws is logged and dropped. Delivery is
     * best effort and at least once, like {@link #onGiveUp}: a process lost between recording the retry and this
     * call never calls it, and an attempt interrupted by a restart runs again without calling it.
     * </p>
     *
     * {@snippet :
     *
     * handler.onRetry(job, "renderer unavailable", Instant.now().plusSeconds(30));
     * }
     *
     * @param job     the job whose attempt failed; its attempt count includes the failed attempt.
     * @param reason  why the attempt failed, as the job's last error records it.
     * @param retryAt when the next attempt is due.
     */
    default void onRetry(final Job job, final String reason, final Instant retryAt) {

        // Most handlers have nothing to show.
    }

    /**
     * Called once when a job of this kind is abandoned for good, so the entity
     * it works on can be marked failed.
     *
     * <p>
     * A job is abandoned when its last attempt fails or is not retryable, when
     * its last attempt overruns the deadline, or when a worker that crashed
     * left it running with its attempts spent. The job is already recorded
     * failed when this runs. The callback runs on the polling thread of the
     * worker that gave the job up, so it should be short; an exception it
     * throws is logged and dropped. Delivery is best effort: a process lost
     * between recording the failure and this call never calls it, so a
     * handler that needs a hard guarantee also corrects the entity where it
     * reads the job.
     * </p>
     *
     * {@snippet :
     *
     * handler.onGiveUp(job, "The job did not finish within PT2M and was stopped.");
     * }
     *
     * @param job    the abandoned job, recorded failed.
     * @param reason why it was given up.
     */
    default void onGiveUp(final Job job, final String reason) {

        // Most handlers have nothing to correct.
    }
}
