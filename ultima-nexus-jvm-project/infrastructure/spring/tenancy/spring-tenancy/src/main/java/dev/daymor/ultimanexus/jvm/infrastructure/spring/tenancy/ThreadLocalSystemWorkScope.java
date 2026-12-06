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

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;

/**
 * The per-thread {@link SystemWorkScope}: {@link #active()} while the current thread runs framework bookkeeping that
 * belongs to no tenant, which {@link TenantContextIdentifierResolver} reads to open such work's session under the
 * reserved {@link TenantContextIdentifierResolver#SYSTEM_TENANT}.
 *
 * {@snippet :
 *
 * ThreadLocalSystemWorkScope scope = new ThreadLocalSystemWorkScope();
 *
 * try (SystemWorkScope.Scope _ = scope.enter()) {
 *
 *     outboxRelay.drain();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContextIdentifierResolver
 * @since  0.9.0
 */
public final class ThreadLocalSystemWorkScope implements SystemWorkScope {

    /** How many scopes the current thread has entered and not yet left. */
    private final ThreadLocal<int[]> depth = ThreadLocal.withInitial(() -> new int[1]);

    @Override
    public Scope enter() {

        depth.get()[0]++;
        return this::leave;
    }

    /**
     * Whether the current thread runs inside an entered scope.
     *
     * @return {@code true} between {@link #enter()} and the close of the scope it returned.
     */
    public boolean active() {

        return depth.get()[0] > 0;
    }

    private void leave() {

        final int[] count = depth.get();
        count[0]--;

        if (count[0] <= 0) {

            depth.remove();
        }
    }
}
