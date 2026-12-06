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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.util.function.Supplier;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Keeps the work on a tenant-scoped source to one tenant at a time.
 *
 * <p>
 * A sweep or an enqueue of a tenant-scoped source runs only under the tenant its pipeline carries, so it reads that
 * tenant's rows and each batch it queues is that tenant's job; without one it is refused rather than run across
 * tenants. A batch of such a source runs under the tenant it was queued under, which the job worker binds.
 * </p>
 *
 * {@snippet :
 *
 * Mono<SweepResult> result = SourceTenancy.confined(definition, () -> sweepOf(source));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceTenancy {

    private SourceTenancy() {

        // Not instantiable
    }

    static <T> Mono<T> confined(final EnrichmentDefinition definition, final Supplier<Mono<T>> work) {

        if (!definition.tenantScoped()) {

            return Mono.defer(work);
        }
        return Mono.deferContextual(context -> {

            final boolean bound = context.<Object>getOrEmpty(TenantPropagation.CONTEXT_KEY)
                .map(Object::toString)
                .filter(tenant -> !tenant.isBlank())
                .isPresent();

            if (!bound) {

                return Mono.error(new TenantRequiredException());
            }
            return work.get();
        });
    }

    static void requireTenantOf(final EnrichmentDefinition definition, final Job job) {

        if (definition.tenantScoped() && job.tenant() == null) {

            throw new NonRetryableJobException(
                "A batch of a tenant-scoped enrichment source was queued with no tenant; it is never run across "
                    + "tenants.");
        }
    }
}
