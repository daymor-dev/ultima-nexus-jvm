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

import java.io.IOException;

import jakarta.servlet.ServletException;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Runs the rest of a servlet request with its tenant bound on the tenant context and the logging context, and
 * clears both afterwards, so a pooled servlet thread never carries one request's tenant into the next.
 *
 * <p>
 * Only the {@code tenant.id} logging key is removed, not the whole logging context: the correlation-id filter
 * owns the final clear, and removing only its own key keeps the tenant filters independent of its order.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TenantBinding {

    private TenantBinding() {

        // Not instantiable
    }

    /**
     * Runs {@code rest} as {@code tenant}, or with no tenant when it is {@code null}.
     *
     * @param  tenantContext    the per-thread tenant holder.
     * @param  loggingContext   the logging context the tenant id is bound onto.
     * @param  tenant           the tenant, {@code null} for none.
     * @param  rest             the rest of the request.
     * @throws ServletException propagated from {@code rest}.
     * @throws IOException      propagated from {@code rest}.
     */
    static void run(
        final TenantContext tenantContext, final LoggingContext loggingContext, final @Nullable String tenant,
        final Rest rest)
        throws ServletException, IOException {

        if (tenant != null) {

            tenantContext.set(tenant);
            loggingContext.bind(CorrelationKeys.TENANT_ID, tenant);
        }

        try {

            rest.proceed();
        } finally {

            tenantContext.clear();
            loggingContext.unbind(CorrelationKeys.TENANT_ID);
        }
    }

    /** The rest of a servlet request. */
    @FunctionalInterface
    interface Rest {

        /**
         * Proceeds with the request.
         *
         * @throws ServletException propagated from the filter chain.
         * @throws IOException      propagated from the filter chain.
         */
        void proceed() throws ServletException, IOException;
    }
}
