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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;
import reactor.util.context.ContextView;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

/**
 * Reads the tenant a reactive producer is bound to and runs a job's work under the tenant it was enqueued under.
 *
 * <p>
 * A reactive pipeline carries its tenant in its context under {@link TenantPropagation#CONTEXT_KEY}, and only falls
 * back to the subscribing thread's tenant when its context carries none. Running a job's work writes its tenant into
 * the context of everything the work subscribes to, and binds it on the thread while the handler assembles that work,
 * so code reading either sees the job's tenant; a job enqueued with no tenant runs with none in both.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Void> attempt = tenants.run(job.tenant(), () -> ReactorFlow.toMono(handler.handle(job)));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobWorker
 * @since  0.9.0
 */
final class ReactiveJobTenants {

    /** The thread-confined binding and its fallback reading. */
    private final JobTenants tenants;

    ReactiveJobTenants(final JobTenants threadTenants) {

        this.tenants = Objects.requireNonNull(threadTenants, "threadTenants");
    }

    @Nullable
    String of(final ContextView context) {

        final String carried = JobTenants.normalized(context.getOrDefault(TenantPropagation.CONTEXT_KEY, null));

        if (carried != null) {

            return carried;
        }
        return tenants.current();
    }

    <T> Mono<T> run(final @Nullable String tenant, final Supplier<Mono<T>> work) {

        return Mono.defer(() -> {

            try (JobTenants.Scope _ = tenants.bind(tenant)) {

                return work.get();
            }
        }).contextWrite(context -> {

            if (tenant == null) {

                return context.delete(TenantPropagation.CONTEXT_KEY);
            }
            return context.put(TenantPropagation.CONTEXT_KEY, tenant);
        });
    }
}
