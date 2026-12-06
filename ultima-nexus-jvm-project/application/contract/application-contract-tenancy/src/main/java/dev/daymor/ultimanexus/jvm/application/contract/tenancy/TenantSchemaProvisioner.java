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

/**
 * Creates a tenant's own database schema and brings its tables up to date: the onboarding step of the
 * {@link TenantStrategy#SCHEMA} strategy.
 *
 * <p>
 * Under the schema strategy every tenant's rows live in a schema of their own, which must exist, with the
 * application's tables, before the tenant's first request. An implementation is idempotent: provisioning a tenant
 * whose schema is current changes nothing, and it is safe to call on every request or every test. The identifier is
 * validated as a schema name first ({@link TenantSchemaName}); a hostile identifier is refused before any statement
 * runs.
 * </p>
 *
 * {@snippet :
 *
 * provisioner.provision("acme");
 *
 * tenantContext.set("acme");
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantSchemaName
 * @since  0.9.0
 */
@FunctionalInterface
public interface TenantSchemaProvisioner {

    /**
     * Makes sure the tenant's schema exists and holds the current tables.
     *
     * @param tenant the tenant identifier, which is also the schema's name.
     */
    void provision(String tenant);
}
