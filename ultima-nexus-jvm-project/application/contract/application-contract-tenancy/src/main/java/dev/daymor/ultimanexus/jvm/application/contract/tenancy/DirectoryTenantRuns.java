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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The tenants of the application's {@link TenantDirectory}, each run as itself through the {@link TenantContext}.
 *
 * <p>
 * The tenant that was bound before a run is bound again afterwards, and none is left bound if there was none, so a
 * reconciliation started from a request or a job never leaves its thread acting for another tenant.
 * </p>
 *
 * {@snippet :
 *
 * TenantRuns runs = new DirectoryTenantRuns(tenantDirectory, tenantContext);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DirectoryTenantRuns implements TenantRuns {

    /** Lists the tenants. */
    private final TenantDirectory directory;

    /** Binds a tenant to the calling thread. */
    private final TenantContext context;

    /**
     * Creates the runs of a directory's tenants.
     *
     * @param directory lists the tenants.
     * @param context   binds a tenant to the calling thread.
     */
    public DirectoryTenantRuns(final TenantDirectory directory, final TenantContext context) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.context = Objects.requireNonNull(context, "context");
    }

    @Override
    public List<String> tenants() {

        return List.copyOf(directory.tenants());
    }

    @Override
    public void within(final String tenant, final Runnable work) {

        Objects.requireNonNull(tenant, "tenant");
        final Optional<Object> previous = context.getCurrentTenant();
        context.set(tenant);

        try {

            work.run();
        } finally {

            if (previous.isPresent()) {

                context.set(previous.get());
            } else {

                context.clear();
            }
        }
    }
}
