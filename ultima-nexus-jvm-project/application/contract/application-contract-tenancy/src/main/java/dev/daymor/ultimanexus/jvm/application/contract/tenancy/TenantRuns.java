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

/**
 * Runs work as each tenant of the application, for work whose tables exist once in every tenant's schema.
 *
 * <p>
 * The attachment of an entity declaring {@code @TenantScoped(strategy = "SCHEMA")} keeps its file rows, its current
 * upload table and its deduplication ledger in each tenant's own schema, so one reading of the tables sees one
 * tenant's rows. The reconciliation therefore runs once per tenant: it binds the tenant, reads that tenant's tables
 * and looks only at the objects under the tenant's key prefix.
 * </p>
 *
 * {@snippet :
 *
 * TenantRuns runs = new DirectoryTenantRuns(tenantDirectory, tenantContext);
 *
 * for (String tenant: runs.tenants()) {
 *
 *     runs.within(tenant, () -> reconcileTables());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface TenantRuns {

    /**
     * Lists the tenants whose files the reconciliation covers.
     *
     * @return the tenant identifiers.
     */
    List<String> tenants();

    /**
     * Runs work with the tenant bound, so every statement it issues reaches that tenant's schema, and unbinds the
     * tenant again however the work ends.
     *
     * @param tenant the tenant to act for.
     * @param work   the work to run.
     */
    void within(String tenant, Runnable work);
}
