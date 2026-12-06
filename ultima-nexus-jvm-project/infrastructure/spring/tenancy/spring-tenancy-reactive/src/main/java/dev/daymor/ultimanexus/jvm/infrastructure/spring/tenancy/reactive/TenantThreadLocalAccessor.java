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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.micrometer.context.ThreadLocalAccessor;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;

/**
 * Restores the Reactor-context tenant into the thread-confined
 * {@link TenantContext} around each reactive operator.
 *
 * <p>
 * The framework's tenant seam is thread-confined, which is exactly wrong
 * for a reactive request: the thread that accepted the request is rarely
 * the thread that runs each stage of the pipeline, so a tenant bound at
 * the edge is invisible downstream. Everything that reads the tenant —
 * tenant-scoped feature flags, the persistence filter, cache keys,
 * observability tags — would then behave as if no tenant were present,
 * silently widening whatever the tenant was supposed to narrow.
 * </p>
 *
 * <p>
 * Reactor's context-propagation hook consults every registered accessor
 * around each operator: it reads the tenant out of the context,
 * {@linkplain #setValue(Object) binds it} for the duration of that
 * operator, and {@linkplain #restore(Object) puts back} whatever was
 * bound before. Existing tenant-aware code keeps reading
 * {@code TenantContext} and never learns the request was reactive.
 * </p>
 *
 * {@snippet :
 * ContextRegistry.getInstance().registerThreadLocalAccessor(new TenantThreadLocalAccessor(tenantContext));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveTenantFilter
 * @see    TenantContext
 * @since  0.9.0
 */
public final class TenantThreadLocalAccessor implements ThreadLocalAccessor<Object> {

    /** The Reactor-context key the tenant is stored under. */
    public static final String CONTEXT_KEY = TenantPropagation.CONTEXT_KEY;

    /** The thread-confined seam the tenant is restored into. */
    private final TenantContext tenantContext;

    /**
     * Creates an accessor over the application's tenant seam.
     *
     * @param tenantContext the thread-confined tenant seam.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The TenantContext is a Spring-managed singleton; storing the shared reference is the "
            + "intended wiring, not a representation exposure.")
    public TenantThreadLocalAccessor(final TenantContext tenantContext) {

        this.tenantContext = tenantContext;
    }

    @Override
    public Object key() {

        return CONTEXT_KEY;
    }

    @Override
    public @Nullable Object getValue() {

        return tenantContext.getCurrentTenant().orElse(null);
    }

    @Override
    public void setValue(final Object value) {

        tenantContext.set(value);
    }

    @Override
    public void setValue() {

        tenantContext.clear();
    }
}
