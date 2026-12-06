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

package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagStore;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrideReloader;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A context whose migration is deliberately slow and registered after the flag store configuration: the reloader's
 * first reload must wait for it, so it meets the table and logs nothing.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FeatureFlagStoreStartupOrderTest {

    /** A fixture of the test. */
    private static final String FLAG = "new-checkout";

    /** A fixture of the test. */
    private static final String REFRESH = "ultima-nexus.feature-flags.store.refresh=PT30S";

    /** A fixture of the test. */
    private static final long WAIT_SECONDS = 10L;

    /** What the database answers while the table does not exist. */
    private static final String MISSING_TABLE = "relation \"feature_flag_override\" does not exist";

    /** Says why a store method is not available. */
    private static final String NOT_USED = "Not used by the test";

    /** Reports what the reloader logs. */
    private static final Logger LOGGER = Logger.getLogger(FlagOverrideReloader.class.getName());

    @Test
    void shouldLoadTheBlockingOverridesOnlyAfterTheMigration() {

        final GatedStore store = new GatedStore();

        final List<LogRecord> logged = run("jdbc", FlagStore.class, store, store.progress, store.firstReload);

        assertThat(store.firstReloadFoundTheTable).isTrue();
        assertThat(logged).isEmpty();
    }

    @Test
    void shouldLoadTheReactiveOverridesOnlyAfterTheMigration() {

        final GatedReactiveStore store = new GatedReactiveStore();

        final List<LogRecord> logged = run("r2dbc", ReactiveFlagStore.class, store, store.progress, store.firstReload);

        assertThat(store.firstReloadFoundTheTable).isTrue();
        assertThat(logged).isEmpty();
    }

    private static <S> List<LogRecord> run(
        final String type, final Class<S> storeType, final S store, final SlowMigrationFixture.Progress progress,
        final CountDownLatch firstReload) {

        final List<LogRecord> logged = new CopyOnWriteArrayList<>();
        final Handler handler = new Handler() {

            @Override
            public void publish(final LogRecord record) {

                logged.add(record);
            }

            @Override
            public void flush() {

                // Nothing is buffered
            }

            @Override
            public void close() {

                // Nothing is held
            }
        };
        final Level previous = LOGGER.getLevel();
        LOGGER.setLevel(Level.ALL);
        LOGGER.addHandler(handler);

        try {

            new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(FeatureFlagStoreAutoConfig.class, FeatureFlagAutoConfig.class,
                    SlowMigrationFixture.Config.class))
                .withBean(SlowMigrationFixture.Progress.class, () -> progress)
                .withBean(storeType, () -> store)
                .withPropertyValues("ultima-nexus.feature-flags.store.type=" + type, REFRESH)
                .run(context -> {

                    assertThat(context).hasNotFailed().hasSingleBean(FlagOverrideReloader.class);
                    assertThat(progress.finished()).as("the context waited for the migration").isTrue();
                    assertThat(firstReload.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
                });
        } finally {

            LOGGER.removeHandler(handler);
            LOGGER.setLevel(previous);
        }
        return logged;
    }

    /**
     * A blocking store that fails like a missing table until the migration has finished.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class GatedStore implements FlagStore {

        /** Tells when the migration has finished. */
        private final SlowMigrationFixture.Progress progress = new SlowMigrationFixture.Progress();

        /** Released by the first reload. */
        private final CountDownLatch firstReload = new CountDownLatch(1);

        /** Whether the first reload ran after the migration. */
        private final AtomicBoolean firstReloadFoundTheTable = new AtomicBoolean();

        /** Whether a reload has happened. */
        private final AtomicBoolean reloaded = new AtomicBoolean();

        @Override
        public Map<String, Boolean> overrides() {

            if (reloaded.compareAndSet(false, true)) {

                firstReloadFoundTheTable.set(progress.finished());
                firstReload.countDown();
            }

            if (!progress.finished()) {

                throw new IllegalStateException(MISSING_TABLE);
            }
            return Map.of(FLAG, false);
        }

        @Override
        public void set(final FlagOverride override) {

            throw new UnsupportedOperationException(NOT_USED);
        }

        @Override
        public void clear(final String name) {

            throw new UnsupportedOperationException(NOT_USED);
        }
    }

    /**
     * A reactive store that fails like a missing table until the migration has finished.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class GatedReactiveStore implements ReactiveFlagStore {

        /** Tells when the migration has finished. */
        private final SlowMigrationFixture.Progress progress = new SlowMigrationFixture.Progress();

        /** Released by the first reload. */
        private final CountDownLatch firstReload = new CountDownLatch(1);

        /** Whether the first reload ran after the migration. */
        private final AtomicBoolean firstReloadFoundTheTable = new AtomicBoolean();

        /** Whether a reload has happened. */
        private final AtomicBoolean reloaded = new AtomicBoolean();

        @Override
        public Flow.Publisher<Map<String, Boolean>> overrides() {

            return JdkFlowAdapter.publisherToFlowPublisher(Mono.fromSupplier(() -> {

                if (reloaded.compareAndSet(false, true)) {

                    firstReloadFoundTheTable.set(progress.finished());
                    firstReload.countDown();
                }

                if (!progress.finished()) {

                    throw new IllegalStateException(MISSING_TABLE);
                }
                return Map.of(FLAG, false);
            }));
        }

        @Override
        public Flow.Publisher<Void> set(final FlagOverride override) {

            throw new UnsupportedOperationException(NOT_USED);
        }

        @Override
        public Flow.Publisher<Void> clear(final String name) {

            throw new UnsupportedOperationException(NOT_USED);
        }
    }
}
