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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;

/**
 * The queues of an application whose tenants each keep one in a schema of their own, as a reactive worker visits them.
 *
 * <p>
 * The default schema's queue (the jobs enqueued with no tenant) comes first, then each tenant's. Work runs in a
 * tenant's queue with the tenant in its Reactor context, which the routing connection factory selects the schema from.
 * </p>
 *
 * {@snippet :
 *
 * Flux<Optional<String>> queues = Flux.fromIterable(TenantQueues.of(tenants));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobWorker
 * @since  0.9.0
 */
final class TenantQueues {

    private TenantQueues() {

        // Not instantiable
    }

    /**
     * Lists the queues in the order they are polled.
     *
     * @param  tenants the application's tenants.
     * @return         the default queue (empty), then one entry per tenant.
     */
    static List<Optional<String>> of(final List<String> tenants) {

        final List<Optional<String>> queues = new ArrayList<>();
        queues.add(Optional.empty());
        tenants.forEach(tenant -> queues.add(Optional.of(tenant)));
        return queues;
    }

    /**
     * Runs work in the queue of a tenant.
     *
     * @param  <T>    the work's element type.
     * @param  tenant the tenant whose queue the work reads and writes, {@code null} for the default queue.
     * @param  work   the work.
     * @return        the work with the tenant in its context.
     */
    static <T> Mono<T> inQueueOf(final @Nullable String tenant, final Mono<T> work) {

        if (tenant == null) {

            return work;
        }
        return work.contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, tenant));
    }
}
