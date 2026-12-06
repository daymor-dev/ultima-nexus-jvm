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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Runs a reload of the flag overrides on a fixed delay, so a write taken by
 * another instance reaches this one.
 *
 * <p>
 * A reload that fails is logged as a warning and the next one runs on
 * schedule; the overrides last loaded stay in force meanwhile. The reloader
 * is started only once the database is initialized (the wiring orders it
 * after the migration tool), so the first reload meets the table and a
 * failure at any time is a real one.
 * </p>
 *
 * {@snippet :
 *
 * FlagOverrideReloader reloader
 *     = new FlagOverrideReloader(() -> overrides.replace(store.overrides()), Duration.ofSeconds(15));
 * reloader.start();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FlagOverrideReloader implements AutoCloseable {

    /** Reports reloads that failed. */
    private static final System.Logger LOGGER = System.getLogger(FlagOverrideReloader.class.getName());

    /** Describes a reload failing. */
    private static final String FAILURE = "Could not reload the feature flag overrides.";

    /** Performs one reload. */
    private final Runnable reload;

    /** The delay between the end of one reload and the start of the next. */
    private final Duration interval;

    /** The single thread the reloads run on. */
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(task -> {

        final Thread thread = new Thread(task, "ultima-nexus-flag-reload");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * Creates the reloader.
     *
     * @param reload   performs one reload; it must not throw for a routine failure.
     * @param interval the delay between reloads.
     */
    public FlagOverrideReloader(final Runnable reload, final Duration interval) {

        this.reload = Objects.requireNonNull(reload, "reload");
        this.interval = Objects.requireNonNull(interval, "interval");
    }

    /**
     * Starts reloading: once now, then on the interval.
     */
    public void start() {

        scheduler.scheduleWithFixedDelay(this::runOnce, 0L, interval.toMillis(), TimeUnit.MILLISECONDS);
    }

    /**
     * Runs one reload on the calling thread, logging a failure.
     */
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public void runOnce() {

        try {

            reload.run();
        } catch (final RuntimeException failure) {

            LOGGER.log(System.Logger.Level.WARNING, FAILURE, failure);
        }
    }

    @Override
    public void close() {

        scheduler.shutdownNow();
    }
}
