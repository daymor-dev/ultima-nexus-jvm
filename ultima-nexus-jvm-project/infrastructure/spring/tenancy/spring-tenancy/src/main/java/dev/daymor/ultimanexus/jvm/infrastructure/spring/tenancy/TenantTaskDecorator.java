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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.core.task.TaskDecorator;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * {@link TaskDecorator} that carries the submitting thread's tenant
 * binding onto the worker thread a task runs on.
 *
 * <p>
 * The {@link TenantContext} is thread-confined and deliberately not
 * inheritable, so a tenant bound on the request thread is invisible to
 * an asynchronous event listener that runs on a separate executor
 * thread. This decorator captures the current tenant at submit time,
 * binds it for the duration of the task, and restores the worker
 * thread's prior tenant afterwards so a pooled or virtual thread reused
 * for an unrelated task does not leak the previous delivery's tenant.
 * </p>
 *
 * <p>
 * Compose it with the framework's MDC decorator on the asynchronous
 * event executor: the MDC decorator keeps logs and observations tagged
 * with the tenant, while this decorator restores the programmatic
 * {@code TenantContext} so domain code on the listener thread — a
 * tenant-scoped repository, a cache lookup — resolves the right tenant.
 * </p>
 *
 * {@snippet :
 * CompositeTaskDecorator decorator
 *     = new CompositeTaskDecorator(List.of(new TenantTaskDecorator(tenantContext), new EventMdcTaskDecorator()));
 * executor.setTaskDecorator(decorator);
 * }
 *
 * @author Malcolm Rozé
 * @see    TaskDecorator
 * @see    TenantContext
 * @since  0.9.0
 */
public final class TenantTaskDecorator implements TaskDecorator {

    /** The thread-confined tenant context the decorator captures and restores. */
    private final TenantContext tenantContext;

    /**
     * Creates a decorator over the given tenant context.
     *
     * @param tenantContext the thread-confined tenant context to
     *                      capture from the submitting thread and restore
     *                      on the worker thread.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The tenant context is an injected singleton shared bean, not encapsulated state.")
    public TenantTaskDecorator(final TenantContext tenantContext) {

        this.tenantContext = tenantContext;
    }

    @Override
    @SuppressWarnings("try")
    public Runnable decorate(final Runnable runnable) {

        final @Nullable Object captured = tenantContext.getCurrentTenant().orElse(null);

        return () -> {

            try (TenantScope ignored = new TenantScope(tenantContext, captured)) {

                runnable.run();
            }
        };
    }

    /**
     * Scoped tenant swap: binds the captured tenant on construction and
     * restores the worker thread's prior tenant on {@link #close()}, so a
     * thrown task still leaves no leaked tenant behind.
     */
    private static final class TenantScope implements AutoCloseable {

        /** The tenant context being swapped. */
        private final TenantContext context;

        /** The worker thread's tenant before the captured one was bound. */
        private final @Nullable Object previous;

        TenantScope(final TenantContext context, final @Nullable Object captured) {

            this.context = context;
            this.previous = context.getCurrentTenant().orElse(null);
            apply(captured);
        }

        @Override
        public void close() {

            apply(previous);
        }

        private void apply(final @Nullable Object tenant) {

            if (tenant == null) {

                context.clear();
            } else {

                context.set(tenant);
            }
        }
    }
}
