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

package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.RunReporting;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

/**
 * A scheduling port that applies the {@code ultima-nexus.schedule.*} configuration to each registration before
 * handing it to the backend.
 *
 * <p>
 * The declared cadence is resolved against the configuration by {@link ScheduleResolver}: a configured cadence
 * replaces the declared one, and a schedule that resolves to nothing is dropped, cancelling any registration
 * already live under that name so that a disabled task never keeps running.
 * </p>
 *
 * {@snippet :
 *
 * ScheduledTaskPort port = new ConfiguredScheduledTaskPort(backend, properties);
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleResolver
 * @since  0.9.0
 */
final class ConfiguredScheduledTaskPort implements ScheduledTaskPort {

    /** The backend that runs the resolved registrations. */
    private final ScheduledTaskPort backend;

    /** The configuration the declared cadences are resolved against. */
    private final ScheduleProperties properties;

    /**
     * Creates the decorating port.
     *
     * @param backend    the backend that runs the resolved registrations.
     * @param properties the configuration the declared cadences are resolved against.
     */
    ConfiguredScheduledTaskPort(final ScheduledTaskPort backend, final ScheduleProperties properties) {

        this.backend = Objects.requireNonNull(backend, "backend");
        this.properties = Objects.requireNonNull(properties, "properties");
    }

    @Override
    public void register(final ScheduleDefinition definition, final Runnable task) {

        final Optional<ScheduleDefinition> resolved = ScheduleResolver.resolve(definition, properties);

        if (resolved.isEmpty()) {

            backend.cancel(definition.name());
            return;
        }
        backend.register(resolved.get(), task);
    }

    @Override
    public void registerReporting(
        final ScheduleDefinition definition, final Supplier<? extends @Nullable RunReporting> task) {

        final Optional<ScheduleDefinition> resolved = ScheduleResolver.resolve(definition, properties);

        if (resolved.isEmpty()) {

            backend.cancel(definition.name());
            return;
        }
        backend.registerReporting(resolved.get(), task);
    }

    @Override
    public
        void registerReactive(final ScheduleDefinition definition, final Supplier<? extends Flow.Publisher<?>> task) {

        final Optional<ScheduleDefinition> resolved = ScheduleResolver.resolve(definition, properties);

        if (resolved.isEmpty()) {

            backend.cancel(definition.name());
            return;
        }
        backend.registerReactive(resolved.get(), task);
    }

    @Override
    public boolean cancel(final String name) {

        return backend.cancel(name);
    }

    @Override
    public List<ScheduleDefinition> schedules() {

        return backend.schedules();
    }

    @Override
    public Optional<Instant> nextFireTime(final String name) {

        return backend.nextFireTime(name);
    }

    @Override
    public Optional<ScheduleRun> lastRun(final String name) {

        return backend.lastRun(name);
    }

    @Override
    public Optional<ScheduleRun> runNow(final String name) {

        return backend.runNow(name);
    }

    @Override
    public CompletionStage<Optional<ScheduleRun>> runNowAsync(final String name) {

        return backend.runNowAsync(name);
    }
}
