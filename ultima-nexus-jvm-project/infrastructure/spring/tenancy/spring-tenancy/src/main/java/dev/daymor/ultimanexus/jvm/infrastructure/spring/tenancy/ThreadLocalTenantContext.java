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

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Thread-confined {@link TenantContext} backed by a {@link ThreadLocal}.
 *
 * <p>
 * The tenant filter calls {@link #set(Object)} at the start of a
 * request and {@link #clear()} in a {@code finally} block at the end;
 * every collaborator running on that thread — the service layer, the
 * cache key generator, the persistence tenant resolver, logging, and
 * observability — reads the same value through {@link #getCurrentTenant()}.
 * </p>
 *
 * <p>
 * The {@code ThreadLocal} is non-inheritable on purpose: a child thread
 * spawned mid-request must not silently inherit the parent's tenant,
 * because that thread is rarely cleared on the same boundary and would
 * leak the tenant. Work that fans out to other threads must propagate
 * the tenant explicitly.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @since  0.9.0
 */
public final class ThreadLocalTenantContext implements TenantContext {

    /** The per-thread tenant holder. */
    private final ThreadLocal<@Nullable Object> holder = new ThreadLocal<>();

    @Override
    public void set(final Object tenant) {

        holder.set(tenant);
    }

    @Override
    public Optional<Object> getCurrentTenant() {

        return Optional.ofNullable(holder.get());
    }

    @Override
    public void clear() {

        holder.remove();
    }
}
