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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * The threads of a started blocking worker: the single thread polls run on,
 * and the virtual threads attempts and their supervisors run on.
 *
 * <p>
 * A poll that throws is logged by the scheduler's error handler and the next
 * one still runs, so a database that is briefly unreachable delays jobs
 * rather than ending the schedule.
 * </p>
 *
 * {@snippet :
 *
 * JobWorkerThreads threads = JobWorkerThreads.create();
 * threads.schedule(worker::poll, settings);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobWorker
 * @since  0.9.0
 */
final class JobWorkerThreads {

    /** The prefix every thread a worker starts is named with. */
    private static final String THREAD_PREFIX = "ultima-nexus-job-";

    /** Reports polls that failed and attempts that ended unrecorded. */
    private static final Logger LOGGER = LoggerFactory.getLogger(JobWorkerThreads.class);

    /** The single thread polls run on. */
    private final ThreadPoolTaskScheduler ticker;

    /** The virtual threads attempts and their supervisors run on. */
    private final ExecutorService executor;

    /**
     * Set before the attempts are interrupted, so an attempt that returns
     * because it was interrupted is handed back rather than recorded as done.
     */
    private final AtomicBoolean stopping = new AtomicBoolean();

    private JobWorkerThreads(final ThreadPoolTaskScheduler ticker, final ExecutorService executor) {

        this.ticker = ticker;
        this.executor = executor;
    }

    static JobWorkerThreads create() {

        final ThreadPoolTaskScheduler pollThread = new ThreadPoolTaskScheduler();
        pollThread.setPoolSize(1);
        pollThread.setThreadNamePrefix(THREAD_PREFIX + "poll-");
        pollThread.setErrorHandler(JobWorkerThreads::reportPollFailure);
        pollThread.initialize();
        final ExecutorService attemptThreads = Executors.newThreadPerTaskExecutor(Thread.ofVirtual()
            .name(THREAD_PREFIX, 0)
            .uncaughtExceptionHandler(JobWorkerThreads::reportUncaught)
            .factory());
        return new JobWorkerThreads(pollThread, attemptThreads);
    }

    void schedule(final Runnable poll, final JobWorkerSettings settings) {

        ticker.scheduleWithFixedDelay(poll, Instant.now().plus(settings.startDelay()), settings.pollInterval());
    }

    void execute(final Runnable task) {

        executor.execute(task);
    }

    Future<?> submit(final Runnable task) {

        return executor.submit(task);
    }

    boolean isStopping() {

        return stopping.get();
    }

    void shutdown(final Duration grace) {

        stopping.set(true);
        ticker.shutdown();
        executor.shutdownNow();

        try {

            if (!executor.awaitTermination(grace.toMillis(), TimeUnit.MILLISECONDS) && LOGGER.isWarnEnabled()) {

                LOGGER.warn("Background jobs were still stopping after {}; their leases hand them back.", grace);
            }
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
        }
    }

    private static void reportPollFailure(final Throwable failure) {

        if (LOGGER.isErrorEnabled()) {

            LOGGER.error("Could not poll the background-job queue; the next poll runs on schedule.", failure);
        }
    }

    private static void reportUncaught(final Thread thread, final Throwable failure) {

        if (LOGGER.isErrorEnabled()) {

            final String name = thread.getName();
            LOGGER.error("A background job ended without its outcome being recorded on {}; its lease hands it back.",
                name, failure);
        }
    }
}
