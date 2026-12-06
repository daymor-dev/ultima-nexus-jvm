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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * A thread-confined {@link TenantContext}, as the tenancy runtime binds it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ThreadTenantContext implements TenantContext {

    /** The tenant of each thread. */
    private final ThreadLocal<Object> tenant = new ThreadLocal<>();

    @Override
    public void set(final Object value) {

        tenant.set(value);
    }

    @Override
    public Optional<Object> getCurrentTenant() {

        return Optional.ofNullable(tenant.get());
    }

    @Override
    public void clear() {

        tenant.remove();
    }
}
