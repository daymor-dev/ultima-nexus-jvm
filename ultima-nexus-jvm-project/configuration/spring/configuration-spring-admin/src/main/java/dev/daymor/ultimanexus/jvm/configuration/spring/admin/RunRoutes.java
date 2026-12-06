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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

/**
 * What every route that starts or follows a run shares, so the schedules, the enrichment sources and the embedding
 * collections answer the same on the servlet and the reactive stack.
 *
 * <p>
 * A start route notes the time before it queues anything ({@link #now()}), then names the run it queued
 * ({@link #ref(String, String, Instant, int)}); a follow route asks {@link #lookup(String, String, String)} whether
 * the identifier belongs to the work the path names and is still inside the retention, then answers the progress as
 * {@link #answer(RunRef, RunProgress, ScheduleRunDetail)}. An identifier that is not one is {@code 400}; one that
 * names other work, or is older than the retention, is {@code 404}, so a caller learns nothing about runs it did not
 * start. The tenant is never read from the identifier: the queue answers for the caller's tenant only.
 * </p>
 *
 * {@snippet :
 *
 * RunRoutes runs = new RunRoutes(Clock.systemUTC(), Duration.ofHours(24));
 *
 * Instant startedAt = runs.now();
 *
 * RunRef run = runs.ref(RunHandle.ENRICHMENT, "track-tags", startedAt, 3);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RunRoutes {

    /** The clock. */
    private final Clock clock;

    /** How long after its start a run can be followed. */
    private final Duration retention;

    /**
     * Creates the helper.
     *
     * @param time      the clock.
     * @param retainFor how long after its start a run can be followed.
     */
    public RunRoutes(final Clock time, final Duration retainFor) {

        this.clock = Objects.requireNonNull(time, "clock");
        this.retention = Objects.requireNonNull(retainFor, "retention");
    }

    /**
     * Returns the time a run starts at, taken before anything is queued.
     *
     * {@snippet :
     *
     * Instant startedAt = runs.now();
     * }
     *
     * @return the current instant.
     */
    public Instant now() {

        return clock.instant();
    }

    /**
     * Names the run a start route queued.
     *
     * {@snippet :
     *
     * RunRef run = runs.ref(RunHandle.EMBEDDING, "docs", startedAt, result.batches());
     * }
     *
     * @param  kind      {@link RunHandle#ENRICHMENT}, {@link RunHandle#EMBEDDING} or {@link RunHandle#SCHEDULE}.
     * @param  name      the source, collection or schedule.
     * @param  startedAt the instant {@link #now()} returned before the work was queued.
     * @param  batches   how many batches the run queued, capped at {@link RunHandle#MAX_BATCHES}.
     * @return           the reference to answer.
     */
    public RunRef ref(final String kind, final String name, final Instant startedAt, final int batches) {

        return RunRef.of(new RunHandle(kind, name, startedAt, Math.min(batches, RunHandle.MAX_BATCHES)));
    }

    /**
     * Checks an identifier a follow route received.
     *
     * {@snippet :
     *
     * RunRoutes.Lookup lookup = runs.lookup(RunHandle.ENRICHMENT, name, runId);
     * }
     *
     * @param  kind  the kind of work the route follows.
     * @param  name  the source, collection or schedule of the path.
     * @param  runId the identifier of the path.
     * @return       the run to follow, or the refusal to answer.
     */
    public Lookup lookup(final String kind, final String name, final String runId) {

        final Optional<RunHandle> decoded = RunHandle.decode(runId);

        if (decoded.isEmpty()) {

            return Lookup.refused(HttpStatus.BAD_REQUEST, AdminError.invalidRunId());
        }
        final RunHandle handle = decoded.get();

        if (!handle.kind().equals(kind)
            || !handle.name().equals(name)
            || handle.startedAt().plus(retention).isBefore(now())) {

            return Lookup.refused(HttpStatus.NOT_FOUND, AdminError.runNotFound());
        }
        return new Lookup(handle, null);
    }

    /**
     * Answers where a run stands.
     *
     * {@snippet :
     *
     * ResponseEntity<Object> response = runs.answer(RunRef.of(handle), progress, null);
     * }
     *
     * @param  run      the run.
     * @param  progress its progress.
     * @param  detail   what the finished run reported, or {@code null}.
     * @return          {@code 200} with the {@link RunReport}.
     */
    public ResponseEntity<Object> answer(
        final RunRef run, final RunProgress progress, final @Nullable ScheduleRunDetail detail) {

        return ResponseEntity.ok(report(run, progress, detail));
    }

    /**
     * Reports where a run stands, with the time of the read.
     *
     * {@snippet :
     *
     * RunReport report = runs.report(run, progress, null);
     * }
     *
     * @param  run      the run.
     * @param  progress its progress.
     * @param  detail   what the finished run reported, or {@code null}.
     * @return          the report.
     */
    public RunReport report(final RunRef run, final RunProgress progress, final @Nullable ScheduleRunDetail detail) {

        return RunReport.of(run, progress, detail, now());
    }

    /**
     * The result of {@link #lookup(String, String, String)}: the run to follow, or the answer that refuses it.
     *
     * @param  handle  the run to follow, {@code null} when refused.
     * @param  refusal the answer that refuses the identifier, {@code null} when accepted.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record Lookup(@Nullable RunHandle handle, @Nullable ResponseEntity<Object> refusal) {

        private static Lookup refused(final HttpStatus status, final AdminError error) {

            return new Lookup(null, ResponseEntity.status(status).body(error));
        }

        /**
         * Tells whether the identifier was refused.
         *
         * @return {@code true} when {@link #refusal()} is the answer.
         */
        public boolean isRefused() {

            return refusal != null;
        }

        /**
         * Returns the run to follow.
         *
         * @return                       the handle of an accepted identifier.
         * @throws IllegalStateException when the identifier was refused.
         */
        public RunHandle accepted() {

            if (handle == null) {

                throw new IllegalStateException("The identifier was refused.");
            }
            return handle;
        }

        /**
         * Returns the answer that refuses the identifier.
         *
         * @return                       the refusal.
         * @throws IllegalStateException when the identifier was accepted.
         */
        public ResponseEntity<Object> answer() {

            if (refusal == null) {

                throw new IllegalStateException("The identifier was accepted.");
            }
            return refusal;
        }
    }
}
