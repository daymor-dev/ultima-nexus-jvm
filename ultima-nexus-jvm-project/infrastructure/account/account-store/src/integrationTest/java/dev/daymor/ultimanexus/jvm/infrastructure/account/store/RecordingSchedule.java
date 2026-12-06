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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.RunReporting;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** A scheduling port that keeps what is registered, so a test runs a purge by name when it chooses. */
final class RecordingSchedule implements ScheduledTaskPort {

    /** The definitions by name. */
    private final Map<String, ScheduleDefinition> definitions = new LinkedHashMap<>();

    /** The blocking tasks by name, each answering what it did. */
    private final Map<String, Supplier<? extends RunReporting>> blocking = new LinkedHashMap<>();

    /** The reactive tasks by name. */
    private final Map<String, Supplier<? extends Flow.Publisher<?>>> reactive = new LinkedHashMap<>();

    /**
     * Runs the purge of a name and answers what it said it did, as a scheduler keeping the run would.
     *
     * @param  name the schedule name.
     * @return      the detail of the run, {@code null} when the task reports nothing.
     */
    @Nullable
    ScheduleRunDetail run(final String name) {

        if (blocking.containsKey(name)) {

            final RunReporting reported = blocking.get(name).get();

            if (reported == null) {

                return null;
            }
            return reported.runDetail();
        }
        return ReactorFlow.toFlux(reactive.get(name).get())
            .ofType(RunReporting.class)
            .map(RunReporting::runDetail)
            .reduce(ScheduleRunDetail::merge)
            .block(StoreItSupport.WAIT);
    }

    @Override
    public void register(final ScheduleDefinition definition, final Runnable task) {

        registerReporting(definition, () -> {

            task.run();
            return null;
        });
    }

    @Override
    public void registerReporting(
        final ScheduleDefinition definition, final Supplier<? extends @Nullable RunReporting> task) {

        definitions.put(definition.name(), definition);
        blocking.put(definition.name(), task);
    }

    @Override
    public
        void registerReactive(final ScheduleDefinition definition, final Supplier<? extends Flow.Publisher<?>> task) {

        definitions.put(definition.name(), definition);
        reactive.put(definition.name(), task);
    }

    @Override
    public boolean cancel(final String name) {

        return definitions.remove(name) != null;
    }

    @Override
    public List<ScheduleDefinition> schedules() {

        return new ArrayList<>(definitions.values());
    }

    @Override
    public Optional<Instant> nextFireTime(final String name) {

        return Optional.empty();
    }

    @Override
    public Optional<ScheduleRun> lastRun(final String name) {

        return Optional.empty();
    }

    @Override
    public Optional<ScheduleRun> runNow(final String name) {

        run(name);
        return Optional.empty();
    }

    @Override
    public CompletionStage<Optional<ScheduleRun>> runNowAsync(final String name) {

        run(name);
        return CompletableFuture.completedFuture(Optional.empty());
    }
}
