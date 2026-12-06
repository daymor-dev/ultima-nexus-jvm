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

package dev.daymor.ultimanexus.jvm.test.functional.spring.batch;

import java.net.URI;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.awaitility.Awaitility;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

/**
 * Launches a generated batch job over HTTP and reads its outcome back from the
 * job-status resource.
 *
 * <p>
 * A trigger answers {@code 202 Accepted} as soon as the launch is queued, and
 * the job-status resource reports {@code SUCCEEDED} once the launch returned —
 * which a job that ran and <em>failed</em> does too. The batch run's own exit
 * status, carried in the resource's {@code result}, is what tells a completed
 * run from a failed one, so every suite asserts it rather than the launch
 * status alone.
 * </p>
 *
 * {@snippet :
 *
 * String location = BatchJobRuns.trigger(requestClient(), getBasePath(), "customerload");
 *
 * long written = BatchJobRuns.awaitCompleted(requestClient(), location);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BatchJobRuns {

    /** The batch sub-path segment appended to the base path. */
    static final String BATCH = "/batch/";

    /** The maximum time a batch job may take to reach a terminal state. */
    static final Duration BATCH_JOB_TIMEOUT = Duration.ofSeconds(20);

    /** The launch status of a job whose run returned. */
    private static final String SUCCEEDED = "SUCCEEDED";

    /** The launch statuses after which the job-status resource no longer changes. */
    private static final Set<String> TERMINAL = Set.of(SUCCEEDED, "FAILED");

    /** The exit status of a batch run that processed its whole input. */
    private static final String COMPLETED = "COMPLETED";

    /** The JSON path of the launch status. */
    private static final String LAUNCH_STATUS_PATH = "$.status";

    /** The JSON path of the batch run's exit status. */
    private static final String RUN_STATUS_PATH = "$.result.status";

    /** The JSON path of the number of items the run wrote. */
    private static final String WRITE_COUNT_PATH = "$.result.writeCount";

    /** The JSON path of a failed launch's error message. */
    private static final String ERROR_PATH = "$.error";

    private BatchJobRuns() {

        // Not instantiable
    }

    /**
     * Triggers a job and returns its job-status location.
     *
     * @param  client   the client the request is sent through
     * @param  basePath the entity's collection path
     * @param  jobPath  the job's path segment below {@code {basePath}/batch/}
     * @return          the job-status location
     */
    static String trigger(final HttpTestClient client, final String basePath, final String jobPath) {

        final URI location = client.post()
            .uri(basePath + BATCH + jobPath)
            .exchange()
            .expectStatus()
            .isAccepted()
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation();

        if (location == null) {

            throw new AssertionError("the batch trigger " + jobPath + " must answer a job-status Location");
        }
        return location.toString();
    }

    /**
     * Waits for a job to finish, asserts its run completed, and returns how
     * many items it wrote.
     *
     * @param  client   the client the job status is read through
     * @param  location the job-status location a trigger answered
     * @return          the number of items the run wrote
     */
    static long awaitCompleted(final HttpTestClient client, final String location) {

        final String launchStatus = Awaitility.await()
            .atMost(BATCH_JOB_TIMEOUT)
            .until(() -> read(client, location, LAUNCH_STATUS_PATH), TERMINAL::contains);

        if (!SUCCEEDED.equals(launchStatus)) {

            throw new AssertionError(
                "the batch job at " + location + " failed to launch: " + read(client, location, ERROR_PATH));
        }
        final String runStatus = read(client, location, RUN_STATUS_PATH);

        if (!COMPLETED.equals(runStatus)) {

            throw new AssertionError(
                "the batch run at " + location + " ended " + runStatus + " instead of " + COMPLETED);
        }
        final AtomicReference<@Nullable Number> written = new AtomicReference<>();
        client.get()
            .uri(location)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(WRITE_COUNT_PATH)
            .<Number>value(written::set);
        return count(written.get(), WRITE_COUNT_PATH);
    }

    /**
     * Reads the entity collection's stored-row total.
     *
     * @param  client    the client the collection is read through
     * @param  basePath  the entity's collection path
     * @param  countPath the JSON path of the total under {@code ?total=true}
     * @return           the stored-row total
     */
    static long storedCount(final HttpTestClient client, final String basePath, final String countPath) {

        final AtomicReference<@Nullable Number> total = new AtomicReference<>();
        client.get()
            .uri(basePath + "?total=true")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(countPath)
            .<Number>value(total::set);
        return count(total.get(), countPath);
    }

    private static String read(final HttpTestClient client, final String location, final String path) {

        final AtomicReference<String> holder = new AtomicReference<>("");
        client.get()
            .uri(location)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(path)
            .<Object>value(value -> holder.set(String.valueOf(value)));
        return holder.get();
    }

    private static long count(final @Nullable Number value, final String path) {

        if (value == null) {

            throw new AssertionError("the response carried no number at " + path);
        }
        return value.longValue();
    }
}
