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
import java.util.concurrent.Flow;

/**
 * Runs the jobs of one kind on the reactive stack.
 *
 * <p>
 * The reactive peer of {@link JobHandler}. The returned publisher is
 * subscribed on the worker's bounded job scheduler, never on an event loop,
 * so a handler whose work blocks — a child process, a file conversion — may
 * block inside it without starving request handling; the scheduler is sized
 * to the sum of the reactive kinds' concurrency. Completing records the job
 * done; an error records a failed attempt. The attempt is cancelled at the
 * kind's deadline.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * public class TranscodeHandler implements ReactiveJobHandler {
 *
 *     @Override
 *     public JobDefinition definition() {
 *
 *         return JobDefinition.of("track.transcode").withKeyPolicy(JobKeyPolicy.REPLACE);
 *     }
 *
 *     @Override
 *     public Flow.Publisher<Void> handle(final Job job) {
 *
 *         return JdkFlowAdapter.publisherToFlowPublisher(transcoder.convert(UUID.fromString(job.payload())));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JobHandler
 * @since  0.9.0
 */
public interface ReactiveJobHandler {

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
     * Flow.Publisher<Void> attempt = handler.handle(job);
     * }
     *
     * @param  job the claimed job.
     * @return     a publisher completing once the attempt has succeeded, or
     *             signalling why it failed.
     */
    Flow.Publisher<Void> handle(Job job);

    /**
     * Called when an attempt of a job of this kind failed and another will follow, so the entity it works on can
     * show that the work is being retried.
     *
     * <p>
     * The failed attempt and its retry date are already recorded when the publisher is subscribed. A failure it
     * signals is logged and dropped. Delivery is best effort and at least once, like {@link #onGiveUp}.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> notice = handler.onRetry(job, "renderer unavailable", Instant.now().plusSeconds(30));
     * }
     *
     * @param  job     the job whose attempt failed; its attempt count includes the failed attempt.
     * @param  reason  why the attempt failed, as the job's last error records it.
     * @param  retryAt when the next attempt is due.
     * @return         a publisher completing once the notice is done; by default one that completes at once.
     */
    default Flow.Publisher<Void> onRetry(final Job job, final String reason, final Instant retryAt) {

        return subscriber -> {

            subscriber.onSubscribe(new Flow.Subscription() {

                @Override
                public void request(final long demand) {

                    // Nothing to emit.
                }

                @Override
                public void cancel() {

                    // Nothing to release.
                }
            });
            subscriber.onComplete();
        };
    }

    /**
     * Called once when a job of this kind is abandoned for good, so the entity
     * it works on can be marked failed.
     *
     * <p>
     * A job is abandoned when its last attempt fails or is not retryable, when
     * its last attempt overruns the deadline, or when a worker that crashed
     * left it running with its attempts spent. The job is already recorded
     * failed when this runs. An error the returned publisher signals is logged
     * and dropped. Delivery is best effort: a process lost between recording
     * the failure and this call never calls it, so a handler that needs a hard
     * guarantee also corrects the entity where it reads the job.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> correction = handler.onGiveUp(job, "renderer unavailable");
     * }
     *
     * @param  job    the abandoned job, recorded failed.
     * @param  reason why it was given up.
     * @return        a publisher completing once the correction is done; by
     *                default one that completes at once.
     */
    default Flow.Publisher<Void> onGiveUp(final Job job, final String reason) {

        return subscriber -> {

            subscriber.onSubscribe(new Flow.Subscription() {

                @Override
                public void request(final long demand) {

                    // Nothing to emit.
                }

                @Override
                public void cancel() {

                    // Nothing to release.
                }
            });
            subscriber.onComplete();
        };
    }
}
