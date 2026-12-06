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

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test proving the tenant task decorator restores the submitting
 * thread's tenant for the decorated task and leaves the worker thread's
 * prior tenant untouched afterwards.
 *
 * @author Malcolm Rozé
 */
class TenantTaskDecoratorTest {

    /** Tenant active on the submitting thread. */
    private static final String SUBMIT_TENANT = "acme";

    /** Tenant pre-bound on the worker thread before the task runs. */
    private static final String WORKER_TENANT = "globex";

    /** Context shared by the decorator and the simulated worker thread. */
    private final TenantContext context = new ThreadLocalTenantContext();

    /** Decorator under test. */
    private final TenantTaskDecorator decorator = new TenantTaskDecorator(context);

    @Test
    void shouldRestoreSubmitThreadTenantInsideTheTask() {

        context.set(SUBMIT_TENANT);
        final AtomicReference<Object> observed = new AtomicReference<>();
        final Runnable decorated = decorator.decorate(() -> observed.set(context.getCurrentTenant().orElse(null)));

        context.clear();
        decorated.run();

        assertThat(observed.get()).isEqualTo(SUBMIT_TENANT);
    }

    @Test
    void shouldRestoreNoTenantWhenNoneWasBoundAtSubmit() {

        context.clear();
        final AtomicReference<Boolean> empty = new AtomicReference<>();
        final Runnable decorated = decorator.decorate(() -> empty.set(context.getCurrentTenant().isEmpty()));

        context.set(WORKER_TENANT);
        decorated.run();

        assertThat(empty.get()).isTrue();
    }

    @Test
    void shouldRestoreWorkerThreadPriorTenantAfterTheTask() {

        context.set(SUBMIT_TENANT);
        final Runnable decorated = decorator.decorate(() -> {

            // body runs under the captured submit tenant
        });

        context.set(WORKER_TENANT);
        decorated.run();

        assertThat(context.getCurrentTenant()).contains(WORKER_TENANT);
    }
}
