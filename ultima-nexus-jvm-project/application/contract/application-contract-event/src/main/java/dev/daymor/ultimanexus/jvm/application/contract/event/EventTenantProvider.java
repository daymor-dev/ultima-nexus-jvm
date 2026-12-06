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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import org.jspecify.annotations.Nullable;

/**
 * Vendor-neutral seam supplying the publishing thread's tenant id to the
 * event-message mapper.
 *
 * <p>
 * Broker delivery flattens an {@link EntityEvent} into an
 * {@link EventMessage} that crosses a process boundary, so the consumer
 * cannot see the publisher's thread-local tenant. This single-method
 * provider lets the mapper stamp the active tenant onto the message
 * without the broker modules depending on the tenancy runtime: when the
 * tenancy feature is present it contributes an implementation backed by
 * the tenant context; otherwise {@link #none()} reports no tenant.
 * </p>
 *
 * {@snippet :
 *
 * EventTenantProvider provider = () -> tenantContext.getCurrentTenantId();
 *
 * EventMessage message = mapper.toMessage(event); // mapper reads provider.currentTenant()
 * }
 *
 * @author Malcolm Rozé
 * @see    EventMessage#tenant()
 * @since  0.9.0
 */
@FunctionalInterface
public interface EventTenantProvider {

    /**
     * Returns the tenant id bound to the current (publishing) thread, or
     * {@code null} when no tenant is active.
     *
     * @return the active tenant id, or {@code null} when none.
     */
    @Nullable
    String currentTenant();

    /**
     * Returns a provider that always reports no tenant — the default when
     * the tenancy runtime is absent.
     *
     * @return a no-tenant provider.
     */
    static EventTenantProvider none() {

        return () -> null;
    }
}
