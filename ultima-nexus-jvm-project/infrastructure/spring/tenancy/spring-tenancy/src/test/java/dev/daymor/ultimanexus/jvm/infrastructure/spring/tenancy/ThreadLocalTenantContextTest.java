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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test proving the thread-local tenant context binds, reads, and
 * clears on the current thread and is invisible to other threads.
 *
 * @author Malcolm Rozé
 */
class ThreadLocalTenantContextTest {

    /** Sample tenant identifier. */
    private static final String TENANT = "acme";

    /** Timeout in seconds for the cross-thread assertion. */
    private static final long TIMEOUT_SECONDS = 5L;

    /** Context under test. */
    private final ThreadLocalTenantContext context = new ThreadLocalTenantContext();

    @Test
    void shouldBindAndReadOnCurrentThread() {

        context.set(TENANT);

        assertThat(context.getCurrentTenant()).contains(TENANT);
    }

    @Test
    void shouldClearBinding() {

        context.set(TENANT);
        context.clear();

        assertThat(context.getCurrentTenant()).isEmpty();
    }

    @Test
    void shouldNotLeakAcrossThreads() throws InterruptedException, ExecutionException, TimeoutException {

        context.set(TENANT);

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {

            final Future<Boolean> otherThreadSeesNoTenant = executor.submit(() -> context.getCurrentTenant().isEmpty());

            assertThat(otherThreadSeesNoTenant.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        }
    }
}
