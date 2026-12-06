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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import reactor.util.context.ContextView;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;

/**
 * Reads the tenant a search request is bound to: the one the reactive pipeline carries (a WebFlux request, a job),
 * else the one bound to the calling thread (a servlet request, read when the search is subscribed on that thread).
 *
 * @param threadTenant the tenant bound to the calling thread, {@code null} without a tenant runtime.
 */
record BoundTenant(@Nullable TenantContext threadTenant) {

    /**
     * The bound tenant.
     *
     * @param  context the pipeline's context.
     * @return         the tenant, empty when none is bound or the bound one renders blank.
     */
    Optional<String> of(final ContextView context) {

        return context.<Object>getOrEmpty(TenantPropagation.CONTEXT_KEY)
            .map(Object::toString)
            .or(this::onThread)
            .filter(tenant -> !tenant.isBlank());
    }

    private Optional<String> onThread() {

        if (threadTenant == null) {

            return Optional.empty();
        }
        return Optional.ofNullable(threadTenant.getCurrentTenantId());
    }
}
