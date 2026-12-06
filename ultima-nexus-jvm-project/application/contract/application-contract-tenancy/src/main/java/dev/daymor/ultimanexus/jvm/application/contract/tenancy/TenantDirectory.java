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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.List;

/**
 * Lists the tenants framework background work runs once per.
 *
 * <p>
 * Work that runs on a schedule carries no tenant, and a store that confines rows to a tenant refuses to run without
 * one. Such work over tenant-scoped rows, for example the backfill sweep of an AI enrichment or an embedding
 * collection, therefore runs once per tenant this directory lists, with that tenant bound, and never reads across
 * tenants. Only the application knows its tenants, so it declares the directory, for example over its own tenant table.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * TenantDirectory tenantDirectory(final TenantRepository tenants) {
 *
 *     return () -> tenants.findAllActiveIds();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @since  0.9.0
 */
@FunctionalInterface
public interface TenantDirectory {

    /**
     * Returns the tenants background work runs for.
     *
     * {@snippet :
     *
     * List<String> tenants = directory.tenants();
     * }
     *
     * @return the tenant identifiers, each non-blank, in the order the work runs them.
     */
    List<String> tenants();
}
