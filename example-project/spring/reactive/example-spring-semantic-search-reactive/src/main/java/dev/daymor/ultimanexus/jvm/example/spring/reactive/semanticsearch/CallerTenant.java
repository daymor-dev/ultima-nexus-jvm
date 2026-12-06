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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Reads the tenant the reactive pipeline is bound to: the tenant of the caller's token on a request, the tenant a
 * batch was queued under on the indexer's worker. Without one the memo SQL is never run, so it never reads or writes
 * across tenants.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CallerTenant {

    private CallerTenant() {

        // Not instantiable
    }

    /**
     * The bound tenant.
     *
     * @return the tenant, or an error of {@link TenantRequiredException} when none is bound.
     */
    static Mono<String> current() {

        return Mono.deferContextual(context -> context.<Object>getOrEmpty(TenantPropagation.CONTEXT_KEY)
            .map(Object::toString)
            .filter(tenant -> !tenant.isBlank())
            .map(Mono::just)
            .orElseGet(() -> Mono.error(new TenantRequiredException())));
    }
}
