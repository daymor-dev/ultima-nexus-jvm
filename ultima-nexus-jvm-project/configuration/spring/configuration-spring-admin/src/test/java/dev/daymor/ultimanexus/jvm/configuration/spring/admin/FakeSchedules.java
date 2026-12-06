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

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

/**
 * A schedule port whose runs the test finishes by hand.
 */
final class FakeSchedules implements ScheduledTaskPort {

    /** The one schedule every test uses. */
    static final String NAME = "nightly-expiry";

    /** When the fake run started. */
    static final Instant STARTED_AT = Instant.parse("2026-10-31T02:00:00Z");

    /** The registered schedules. */
    private final List<ScheduleDefinition> definitions
        = new ArrayList<>(List.of(ScheduleDefinition.cron(NAME, "0 0 2 * * *", ZoneOffset.UTC, Duration.ZERO)));

    /** The last runs. */
    private final Map<String, ScheduleRun> last = new ConcurrentHashMap<>();

    /** The runs the test has not finished yet. */
    private final List<CompletableFuture<Optional<ScheduleRun>>> pending = new ArrayList<>();

    /** How many runs were started. */
    private int starts;

    /** The outcome every run finishes with at once, when the test does not finish runs by hand. */
    private ScheduleOutcome instantOutcome;

    /** What every run that finishes at once says it did, when the test sets one. */
    private ScheduleRunDetail instantDetail;

    /** The failure the next start throws, if any. */
    private RuntimeException startFailure;

    void finishAtOnceWith(final ScheduleOutcome outcome) {

        this.instantOutcome = outcome;
    }

    void finishAtOnceWithDetail(final ScheduleRunDetail detail) {

        this.instantDetail = detail;
    }

    int started() {

        return starts;
    }

    void failToStartWith(final RuntimeException failure) {

        this.startFailure = failure;
    }

    void recordLastRun(final ScheduleRun run) {

        last.put(run.scheduleName(), run);
    }

    void finishNext(final ScheduleRun run) {

        pending.removeFirst().complete(Optional.of(run));
    }

    void failNext(final Throwable failure) {

        pending.removeFirst().completeExceptionally(failure);
    }

    static ScheduleRun run(final ScheduleOutcome outcome, final Instant startedAt) {

        final ScheduleRun base = run(outcome);

        return new ScheduleRun(base.scheduleName(), startedAt, base.duration(), outcome, base.failureMessage());
    }

    static ScheduleRun run(final ScheduleOutcome outcome) {

        String failure = null;

        if (outcome == ScheduleOutcome.FAILED) {

            failure = "java.sql.SQLException: password authentication failed";
        }
        return new ScheduleRun(NAME, STARTED_AT, Duration.ofMillis(AdminFixtures.RUN_MILLIS), outcome, failure);
    }

    @Override
    public void register(final ScheduleDefinition definition, final Runnable task) {

        definitions.add(definition);
    }

    @Override
    public
        void registerReactive(final ScheduleDefinition definition, final Supplier<? extends Flow.Publisher<?>> task) {

        definitions.add(definition);
    }

    @Override
    public boolean cancel(final String name) {

        return definitions.removeIf(definition -> definition.name().equals(name));
    }

    @Override
    public List<ScheduleDefinition> schedules() {

        return List.copyOf(definitions);
    }

    @Override
    public Optional<Instant> nextFireTime(final String name) {

        return Optional.of(STARTED_AT.plus(Duration.ofDays(1)));
    }

    @Override
    public Optional<ScheduleRun> lastRun(final String name) {

        return Optional.ofNullable(last.get(name));
    }

    @Override
    public Optional<ScheduleRun> runNow(final String name) {

        return runNowAsync(name).toCompletableFuture().join();
    }

    @Override
    public CompletionStage<Optional<ScheduleRun>> runNowAsync(final String name) {

        if (startFailure != null) {

            throw startFailure;
        }
        starts++;

        if (instantOutcome != null) {

            return CompletableFuture.completedFuture(Optional.of(run(instantOutcome).withDetail(instantDetail)));
        }
        final CompletableFuture<Optional<ScheduleRun>> future = new CompletableFuture<>();
        pending.add(future);
        return future;
    }
}
