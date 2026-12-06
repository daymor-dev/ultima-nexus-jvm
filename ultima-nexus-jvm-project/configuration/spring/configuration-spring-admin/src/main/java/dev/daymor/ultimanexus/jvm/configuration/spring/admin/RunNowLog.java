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

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;

/**
 * Remembers, for a bounded number of run-now requests, whether each is still going and how it ended, so the route that
 * follows a run by its identifier can answer.
 *
 * <p>
 * The log is per instance, like the schedule's own last run: a run is followed on the instance that started it. It
 * holds at most {@link #CAPACITY} requests; the oldest is dropped first, so memory never grows with the number of
 * requests, and it keeps nothing but the instant of the request and the run the port reported.
 * </p>
 *
 * {@snippet :
 *
 * RunNowLog log = new RunNowLog();
 *
 * log.begin("nightly-expiry", startedAt);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RunNowLog {

    /** The most requests kept. */
    static final int CAPACITY = 256;

    /** The requests, oldest first. */
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    /** The latest finished run of each schedule, kept before its entry reports the end. */
    private final Map<String, Finished> lasts = new ConcurrentHashMap<>();

    /** The keys of the requests, oldest first. */
    private final Queue<String> order = new ConcurrentLinkedQueue<>();

    /**
     * Notes that a run was requested and goes on.
     *
     * @param schedule    the schedule.
     * @param requestedAt the instant of the request, to the millisecond.
     */
    void begin(final String schedule, final Instant requestedAt) {

        final String key = key(schedule, requestedAt);

        entries.put(key, new Entry(null));
        order.add(key);

        while (order.size() > CAPACITY) {

            final String oldest = order.poll();

            if (oldest != null) {

                entries.remove(oldest);
            }
        }
    }

    /**
     * Notes how a requested run ended.
     *
     * @param schedule    the schedule.
     * @param requestedAt the instant of the request, to the millisecond.
     * @param run         what the port reported, {@code null} when the run ended abnormally.
     */
    void finish(final String schedule, final Instant requestedAt, final @Nullable ScheduleRun run) {

        // The last run is kept before the entry reports the end, so a client that reads a finished run and then the
        // listing finds the same run there, whatever order the port recorded its own last run in.
        if (run != null) {

            lasts.merge(schedule, new Finished(requestedAt, run), RunNowLog::later);
        }
        entries.computeIfPresent(key(schedule, requestedAt), (name, entry) -> new Entry(Optional.ofNullable(run)));
    }

    /**
     * Returns the latest run of a schedule that finished through a request of this log.
     *
     * @param  schedule the schedule.
     * @return          the run and the instant it was requested at, empty when none finished.
     */
    Optional<Finished> lastFinished(final String schedule) {

        return Optional.ofNullable(lasts.get(schedule));
    }

    private static Finished later(final Finished current, final Finished next) {

        if (next.run().startedAt().isBefore(current.run().startedAt())) {

            return current;
        }
        return next;
    }

    /**
     * Finds a requested run.
     *
     * @param  schedule    the schedule.
     * @param  requestedAt the instant of the request, to the millisecond.
     * @return             the entry, empty when the request is unknown or was dropped.
     */
    Optional<Entry> find(final String schedule, final Instant requestedAt) {

        return Optional.ofNullable(entries.get(key(schedule, requestedAt)));
    }

    private static String key(final String schedule, final Instant requestedAt) {

        return schedule + "@" + requestedAt.toEpochMilli();
    }

    /**
     * One requested run.
     *
     * @param  outcome {@code null} while the run goes on, otherwise what the port reported; the optional is empty for a
     *                 run that ended abnormally.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    record Entry(@Nullable Optional<ScheduleRun> outcome) {

        /**
         * Tells whether the run has ended.
         *
         * @return {@code true} once the run ended, normally or not.
         */
        boolean ended() {

            return outcome != null;
        }
    }

    record Finished(Instant requestedAt, ScheduleRun run) {}
}
