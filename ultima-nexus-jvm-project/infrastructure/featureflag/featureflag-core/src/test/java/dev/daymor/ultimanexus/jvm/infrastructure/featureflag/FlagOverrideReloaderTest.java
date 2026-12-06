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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FlagOverrideReloaderTest {

    /** Held strongly so the level set by a test is not lost to garbage collection. */
    private static final Logger LOGGER = Logger.getLogger(FlagOverrideReloader.class.getName());

    /** A fixture value shared by the tests. */
    private static final long WAIT_SECONDS = 5L;

    /** A fixture value shared by the tests. */
    private static final int RUNS = 3;

    /** A fixture value shared by the tests. */
    private static final int FAILING_CALL = 1;

    /** A fixture value shared by the tests. */
    private static final Duration INTERVAL = Duration.ofMillis(RUNS * RUNS);

    @Test
    void shouldReloadRepeatedlyAfterStart() throws InterruptedException {

        final CountDownLatch runs = new CountDownLatch(RUNS);

        try (FlagOverrideReloader reloader = new FlagOverrideReloader(runs::countDown, INTERVAL)) {

            reloader.start();

            assertThat(runs.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void shouldKeepReloadingWhenOneReloadFails() throws InterruptedException {

        final AtomicInteger calls = new AtomicInteger();
        final CountDownLatch recovered = new CountDownLatch(1);

        try (FlagOverrideReloader reloader = new FlagOverrideReloader(() -> {

            if (calls.incrementAndGet() == FAILING_CALL) {

                throw new IllegalStateException("database unavailable");
            }
            recovered.countDown();
        }, INTERVAL)) {

            reloader.start();

            assertThat(recovered.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void shouldLogEveryFailedReloadAsWarning() {

        assertThat(failingRuns(2)).containsExactly(Level.WARNING, Level.WARNING);
    }

    private static List<Level> failingRuns(final int count) {

        final List<Level> levels = new ArrayList<>();
        final Handler handler = new Handler() {

            @Override
            public void publish(final LogRecord record) {

                levels.add(record.getLevel());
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

        try (FlagOverrideReloader reloader = new FlagOverrideReloader(() -> {

            throw new IllegalStateException("relation does not exist");
        }, INTERVAL)) {

            for (int run = 0; run < count; run++) {

                reloader.runOnce();
            }
        } finally {

            LOGGER.removeHandler(handler);
            LOGGER.setLevel(previous);
        }
        return levels;
    }
}
