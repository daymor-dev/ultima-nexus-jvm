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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.util.Optional;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Reads the tenant the work on a tenant-scoped collection runs under.
 *
 * <p>
 * A tenant-scoped collection is swept, scanned and indexed only under the tenant its pipeline carries, and its batches
 * run under the tenant they were queued under; without one the work is refused rather than run across tenants. A
 * collection that is not tenant-scoped runs with no tenant whatever the pipeline carries.
 * </p>
 *
 * {@snippet :
 *
 * Mono<IndexSweep> sweep = IndexTenant.of(definition).flatMap(tenant -> sweepUnder(source, tenant.orElse(null)));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class IndexTenant {

    private IndexTenant() {

        // Not instantiable
    }

    static Mono<Optional<String>> of(final EmbeddingDefinition definition) {

        if (!definition.tenantScoped()) {

            return Mono.just(Optional.empty());
        }
        return Mono.deferContextual(context -> {

            final Optional<String> carried = context.<Object>getOrEmpty(TenantPropagation.CONTEXT_KEY)
                .map(Object::toString)
                .filter(tenant -> !tenant.isBlank());

            if (carried.isEmpty()) {

                return Mono.error(new TenantRequiredException());
            }
            return Mono.just(carried);
        });
    }

    static Optional<String> of(final EmbeddingDefinition definition, final Job job) {

        if (!definition.tenantScoped()) {

            return Optional.empty();
        }

        final String tenant = job.tenant();

        if (tenant == null) {

            throw new NonRetryableJobException(
                "A batch of a tenant-scoped embedding collection was queued with no tenant; it is never run across "
                    + "tenants.");
        }
        return Optional.of(tenant);
    }
}
