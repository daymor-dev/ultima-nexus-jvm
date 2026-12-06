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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * A port that only keeps the blocking registration, so the default of the reporting registration is observable.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BlockingOnlyPort implements ScheduledTaskPort {

    /** Receives the task of the blocking registration. */
    private final AtomicReference<Runnable> registered;

    BlockingOnlyPort(final AtomicReference<Runnable> target) {

        this.registered = target;
    }

    @Override
    public void register(final ScheduleDefinition definition, final Runnable task) {

        registered.set(task);
    }

    @Override
    public
        void registerReactive(final ScheduleDefinition definition, final Supplier<? extends Flow.Publisher<?>> task) {

        throw new UnsupportedOperationException();
    }

    @Override
    public boolean cancel(final String name) {

        return false;
    }

    @Override
    public List<ScheduleDefinition> schedules() {

        return List.of();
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

        return Optional.empty();
    }

    @Override
    public CompletionStage<Optional<ScheduleRun>> runNowAsync(final String name) {

        return CompletableFuture.completedFuture(Optional.empty());
    }
}
