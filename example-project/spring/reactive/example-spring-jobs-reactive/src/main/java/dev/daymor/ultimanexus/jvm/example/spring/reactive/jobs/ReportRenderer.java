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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.jobs;

import java.time.Duration;
import java.util.concurrent.Flow;
import java.util.concurrent.locks.LockSupport;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Renders a report in the background.
 *
 * <p>
 * The work blocks — as a real renderer calling a native library or a child
 * process would — and that is safe here: the worker subscribes every attempt
 * on its bounded job scheduler, never on an event loop. A report's
 * renditions run one at a time, and a newer request replaces an older one
 * still waiting, since rendering the older one would only be overwritten.
 * </p>
 *
 * <p>
 * The job's payload is the rendering instruction. Besides {@link #RENDER},
 * the example accepts instructions that make each path of the queue
 * observable by hand: {@link #FLAKY} fails its first attempt and succeeds on
 * the retry, {@link #BROKEN} fails every attempt and is given up,
 * {@link #REJECTED} fails in a way no retry can change, {@link #SLOW} takes
 * a while, and {@link #HANG} outlives the deadline and is stopped.
 * </p>
 *
 * {@snippet :
 *
 * jobQueue.enqueue(JobRequest.of(ReportRenderer.KIND, reportId.toString(), ReportRenderer.RENDER));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReportRenditionController
 * @since  0.9.0
 */
@Component
public final class ReportRenderer implements ReactiveJobHandler {

    /** The kind report renditions are enqueued under. */
    public static final String KIND = "report.render";

    /** Renders the report. */
    public static final String RENDER = "render";

    /** Fails the first attempt, then renders. */
    public static final String FLAKY = "flaky";

    /** Fails every attempt. */
    public static final String BROKEN = "broken";

    /** Fails in a way no retry can change. */
    public static final String REJECTED = "reject";

    /** Renders, slowly. */
    public static final String SLOW = "slow";

    /** Never finishes within the deadline. */
    public static final String HANG = "hang";

    /** How long one attempt may run. */
    private static final Duration DEADLINE = Duration.ofSeconds(3);

    /** How many renditions one instance runs at once. */
    private static final int CONCURRENCY = 2;

    /** The number {@link Job#attempts()} reports while the first attempt runs. */
    private static final int FIRST_ATTEMPT = 1;

    /** How many attempts a rendition gets. */
    private static final int MAX_ATTEMPTS = 3;

    /** The wait after the first failed attempt. */
    private static final Duration FIRST_BACKOFF = Duration.ofMillis(500);

    /** How much each successive wait grows. */
    private static final double BACKOFF_GROWTH = 2.0;

    /** The longest wait between two attempts. */
    private static final Duration MAX_BACKOFF = Duration.ofSeconds(2);

    /** How long an ordinary rendering takes. */
    private static final Duration RENDER_TIME = Duration.ofMillis(100);

    /** How long a slow rendering takes, well inside the deadline. */
    private static final Duration SLOW_TIME = Duration.ofMillis(1_500);

    /** How long a hanging rendering would take, well past the deadline. */
    private static final Duration HANG_TIME = Duration.ofSeconds(30);

    @Override
    public JobDefinition definition() {

        return JobDefinition.of(KIND)
            .withDeadline(DEADLINE)
            .withConcurrency(CONCURRENCY)
            .withKeyPolicy(JobKeyPolicy.REPLACE)
            .withRetryPolicy(new JobRetryPolicy(MAX_ATTEMPTS, FIRST_BACKOFF, BACKOFF_GROWTH, MAX_BACKOFF));
    }

    @Override
    public Flow.Publisher<Void> handle(final Job job) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> perform(job)));
    }

    private static void perform(final Job job) {

        switch (job.payload()) {

            case FLAKY -> renderUnlessFirstAttempt(job);
            case BROKEN -> throw new IllegalStateException("The report template could not be rendered.");
            case REJECTED -> throw new NonRetryableJobException("The report has no template to render.");
            case SLOW -> pause(SLOW_TIME);
            case HANG -> pause(HANG_TIME);
            default -> pause(RENDER_TIME);
        }
    }

    private static void renderUnlessFirstAttempt(final Job job) {

        if (job.attempts() == FIRST_ATTEMPT) {

            throw new IllegalStateException("The renderer was busy; the rendition is tried again.");
        }
        pause(RENDER_TIME);
    }

    // Parking rather than sleeping: an attempt stopped at its deadline is interrupted, and a parked thread returns
    // at once instead of making the renderer handle an InterruptedException it has no use for.
    private static void pause(final Duration duration) {

        LockSupport.parkNanos(duration.toNanos());
    }
}
