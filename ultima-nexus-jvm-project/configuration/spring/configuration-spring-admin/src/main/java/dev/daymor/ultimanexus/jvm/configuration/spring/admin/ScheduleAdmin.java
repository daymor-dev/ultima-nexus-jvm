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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

/**
 * Lists the schedules and runs one now, for both stacks.
 *
 * <p>
 * <strong>Bounds.</strong> Only a name that is registered is ever run, a name outside the accepted pattern is
 * refused before it is looked up, and a schedule runs at most once at a time through this class: a second request
 * while the first run is going is answered as {@link RunResult.Status#RUNNING}, so the guard never grows beyond
 * the registered schedules. A run that outlasts the configured wait is answered as
 * {@link RunResult.Status#TIMED_OUT} and keeps its guard until it ends. Across instances the port's cluster lock
 * decides, which surfaces as {@link RunResult.Status#NOT_OWNED}.
 * </p>
 *
 * {@snippet :
 *
 * RunResult result = scheduleAdmin.run("nightly-expiry").toCompletableFuture().join();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The facade over the port, the guard, the log and the views of one run: it is coupled to each by design.
@SuppressWarnings("PMD.CouplingBetweenObjects")
public class ScheduleAdmin {

    /** The accepted schedule names: short and free of anything a path or a log line could misread. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._:-]{1,128}");

    /** Reports what could not be run. */
    private static final Logger LOG = LoggerFactory.getLogger(ScheduleAdmin.class);

    /** The schedules. */
    private final ScheduledTaskPort schedules;

    /** How long a request waits for a run. */
    private final Duration wait;

    /** How a run is shown. */
    private final RunViews views;

    /** The schedules this class is running now. */
    private final Set<String> running = ConcurrentHashMap.newKeySet();

    /** The run-now requests, so a run can be followed by its identifier. */
    private final RunNowLog requests = new RunNowLog();

    /** The rules shared with the routes of the other runs. */
    private final RunRoutes runs;

    /** Follows a run by its identifier. */
    private final ScheduleRunProgress followed;

    /**
     * Creates the service with no follower and the system clock.
     *
     * @param port       the schedules.
     * @param properties the wait and whether failure messages are returned.
     */
    public ScheduleAdmin(final ScheduledTaskPort port, final AdminProperties properties) {

        this(port, properties, new RunRoutes(Clock.systemUTC(), properties.runRetention()), List.of());
    }

    /**
     * Creates the service.
     *
     * @param port       the schedules.
     * @param properties the wait and whether failure messages are returned.
     * @param routes     the rules shared with the routes of the other runs.
     * @param owners     who names the work a schedule's run queued.
     */
    public ScheduleAdmin(
        final ScheduledTaskPort port, final AdminProperties properties, final RunRoutes routes,
        final List<RunFollower> owners) {

        this.schedules = port;
        this.wait = properties.runTimeout();
        this.runs = routes;
        this.views = new RunViews(properties.exposeFailureMessages(), owners);
        this.followed = new ScheduleRunProgress(routes, requests, port, views);
    }

    /**
     * Lists the registered schedules.
     *
     * @return the schedules in registration order.
     */
    public List<ScheduleView> list() {

        return schedules.schedules().stream().map(this::view).toList();
    }

    /**
     * Runs one schedule now and waits for the run, up to the configured wait.
     *
     * @param  name the schedule name from the request.
     * @return      the result, never failing.
     */
    public CompletionStage<RunResult> run(final String name) {

        final RunResult refused = admit(name);

        if (refused != null) {

            return CompletableFuture.completedFuture(refused);
        }
        final Instant requestedAt = runs.now().truncatedTo(ChronoUnit.MILLIS);
        final CompletableFuture<RunResult> result = new CompletableFuture<>();

        launch(name, requestedAt)
            .whenComplete((outcome, failure) -> result.complete(outcomeOf(name, requestedAt, outcome, failure)));
        return result.completeOnTimeout(new RunResult(RunResult.Status.TIMED_OUT, null, ref(name, requestedAt), null),
            wait.toMillis(), TimeUnit.MILLISECONDS);
    }

    /**
     * Starts one schedule now and answers at once, without waiting for the run.
     *
     * <p>
     * The run goes on; its identifier is followed with {@link #progress(String, String)}. A second request while the
     * run goes is answered as {@link RunResult.Status#RUNNING}, as for {@link #run(String)}.
     * </p>
     *
     * @param  name the schedule name from the request.
     * @return      {@link RunResult.Status#STARTED} with the run to follow, or the refusal.
     */
    public RunResult start(final String name) {

        final RunResult refused = admit(name);

        if (refused != null) {

            return refused;
        }
        final Instant requestedAt = runs.now().truncatedTo(ChronoUnit.MILLIS);
        final RunRef ref = ref(name, requestedAt);

        launch(name, requestedAt);
        return new RunResult(RunResult.Status.STARTED, null, ref, followed.started(ref, requestedAt));
    }

    /**
     * Answers where a run started through this class stands.
     *
     * <p>
     * A run is followed on the instance that started it, as the schedule's own last run is. An identifier of another
     * schedule, an expired one or one this instance does not know is {@code 404}.
     * </p>
     *
     * @param  name  the schedule name of the path.
     * @param  runId the run identifier of the path.
     * @return       {@code 200} with the {@link RunReport}, {@code 400} or {@code 404}.
     */
    public ResponseEntity<Object> progress(final String name, final String runId) {

        return followed.follow(name, runId);
    }

    private CompletableFuture<Optional<ScheduleRun>> launch(final String name, final Instant requestedAt) {

        requests.begin(name, requestedAt);
        // Starting inside a future turns a throwing port into a failed stage, so one path handles both failures.
        final CompletableFuture<Optional<ScheduleRun>> started
            = CompletableFuture.supplyAsync(() -> schedules.runNowAsync(name), Runnable::run)
                .thenCompose(stage -> stage);

        started.whenComplete((run, failure) -> {

            requests.finish(name, requestedAt, endedRun(run, failure));
            running.remove(name);
        });
        return started;
    }

    private static @Nullable
        ScheduleRun endedRun(final @Nullable Optional<ScheduleRun> run, final @Nullable Throwable failure) {

        if (failure != null || run == null) {

            return null;
        }
        return run.orElse(null);
    }

    private RunRef ref(final String name, final Instant requestedAt) {

        return runs.ref(RunHandle.SCHEDULE, name, requestedAt, 0);
    }

    /**
     * Checks the name and takes the run guard.
     *
     * @param  name the schedule name from the request.
     * @return      the refusal, or {@code null} when the guard was taken and the run may start.
     */
    static boolean acceptable(final String name) {

        return NAME.matcher(name).matches();
    }

    private @Nullable RunResult admit(final String name) {

        if (acceptable(name)) {

            return guard(name);
        }
        return RunResult.of(RunResult.Status.INVALID_NAME);
    }

    private @Nullable RunResult guard(final String name) {

        if (schedules.schedules().stream().noneMatch(definition -> definition.name().equals(name))) {

            return RunResult.of(RunResult.Status.NOT_FOUND);
        }

        if (running.add(name)) {

            return null;
        }
        return RunResult.of(RunResult.Status.RUNNING);
    }

    private RunResult outcomeOf(
        final String name, final Instant requestedAt, final @Nullable Optional<ScheduleRun> run,
        final @Nullable Throwable failure) {

        if (failure == null && run != null) {

            return resultOf(run, requestedAt);
        }
        return failed(name, failure);
    }

    private RunResult failed(final String name, final @Nullable Throwable failure) {

        LOG.warn("Run-now of schedule '{}' failed.", name, failure);
        return RunResult.of(RunResult.Status.ERROR);
    }

    private RunResult resultOf(final Optional<ScheduleRun> run, final Instant requestedAt) {

        if (run.isEmpty()) {

            return RunResult.of(RunResult.Status.NOT_FOUND);
        }
        final ScheduleRun finished = run.get();

        return switch (finished.outcome()) {

            case SKIPPED -> RunResult.of(RunResult.Status.RUNNING);
            case NOT_OWNED -> RunResult.of(RunResult.Status.NOT_OWNED);
            case SUCCEEDED, FAILED -> views.completed(finished, ref(finished.scheduleName(), requestedAt));
        };
    }

    private @Nullable RunView lastRunOf(final String name) {

        final Optional<RunNowLog.Finished> ended = requests.lastFinished(name);
        final Optional<ScheduleRun> recorded = schedules.lastRun(name);

        if (ended.isPresent()
            && recorded.filter(run -> run.startedAt().isAfter(ended.get().run().startedAt())).isEmpty()) {

            return views.view(ended.get().run(), ref(name, ended.get().requestedAt()));
        }
        return recorded.map(views::view).orElse(null);
    }

    private ScheduleView view(final ScheduleDefinition definition) {

        final String name = definition.name();
        final @Nullable String cadence = Optional.ofNullable(definition.cron())
            .or(() -> Optional.ofNullable(definition.interval()).map(Duration::toString))
            .orElse(null);

        return new ScheduleView(name, definition.kind().name(), true, running.contains(name), cadence,
            schedules.nextFireTime(name).map(Instant::toString).orElse(null), lastRunOf(name));
    }
}
