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

import java.util.Objects;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationFilter;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Micrometer {@link ObservationFilter} that stamps the active tenant as
 * a low-cardinality {@code tenant} dimension on every observation.
 *
 * <p>
 * Registered against the application's {@code ObservationRegistry}, the
 * filter runs for every observation the framework or Spring Boot opens —
 * the per-CRUD-operation observations and {@code http.server.requests}
 * alike — so metrics, traces, and the framework's logging records all
 * carry the tenant as a queryable dimension. A request with no tenant
 * bound is tagged {@code tenant=none} rather than left untagged, keeping
 * the dimension cardinality stable across a mixed single/multi-tenant
 * deployment.
 * </p>
 *
 * {@snippet :
 * ObservationRegistry registry = ObservationRegistry.create();
 * registry.observationConfig().observationFilter(new TenantObservationFilter(tenantContext));
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @since  0.9.0
 */
public final class TenantObservationFilter implements ObservationFilter {

    /** Low-cardinality tag key carrying the active tenant identifier. */
    public static final String TENANT_TAG = "tenant";

    /** Tag value used when no tenant is bound on the current thread. */
    public static final String NO_TENANT = "none";

    /** The per-thread tenant holder the dimension is read from. */
    private final TenantContext tenantContext;

    /**
     * Creates a filter reading the active tenant from
     * {@code tenantContext}.
     *
     * @param tenantContext the per-thread tenant holder.
     */
    public TenantObservationFilter(final TenantContext tenantContext) {

        this.tenantContext = Objects.requireNonNull(tenantContext, "tenantContext");
    }

    @Override
    public Observation.Context map(final Observation.Context context) {

        final String tenant = tenantContext.getCurrentTenant().map(Object::toString).orElse(NO_TENANT);
        return context.addLowCardinalityKeyValue(KeyValue.of(TENANT_TAG, tenant));
    }
}
