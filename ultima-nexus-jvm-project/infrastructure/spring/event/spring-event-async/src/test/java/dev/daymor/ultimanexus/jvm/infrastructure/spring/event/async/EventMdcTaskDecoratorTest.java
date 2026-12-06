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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.assertj.core.api.Assertions.assertThat;

class EventMdcTaskDecoratorTest {

    /** The MDC key the tests bind and read back. */
    private static final String KEY = "tenantId";

    /** The MDC value the tests propagate across the thread boundary. */
    private static final String VALUE = "acme";

    /** The decorator under test. */
    private final EventMdcTaskDecorator decorator = new EventMdcTaskDecorator();

    @AfterEach
    void clearMdc() {

        MDC.clear();
    }

    @Test
    void shouldCarrySubmittingThreadMdcOntoTaskWhenDecorated() throws InterruptedException {

        MDC.put(KEY, VALUE);
        final AtomicReference<String> seen = new AtomicReference<>();
        final Runnable decorated = decorator.decorate(() -> seen.set(MDC.get(KEY)));

        final Thread worker = new Thread(decorated);
        worker.start();
        worker.join();

        assertThat(seen.get()).isEqualTo(VALUE);
    }

    @Test
    void shouldRestoreWorkerThreadStateWhenTaskCompletes() {

        MDC.put(KEY, VALUE);
        final Runnable decorated = decorator.decorate(() -> {

            // no-op body; the decorator manages the MDC lifecycle
        });

        decorated.run();

        assertThat(MDC.get(KEY)).isEqualTo(VALUE);
    }

    @Test
    void shouldClearLeakedContextWhenSubmittingThreadHadNoMdc() {

        final Runnable decorated = decorator.decorate(() -> MDC.put(KEY, "leaked"));

        decorated.run();

        assertThat(MDC.get(KEY)).isNull();
    }
}
