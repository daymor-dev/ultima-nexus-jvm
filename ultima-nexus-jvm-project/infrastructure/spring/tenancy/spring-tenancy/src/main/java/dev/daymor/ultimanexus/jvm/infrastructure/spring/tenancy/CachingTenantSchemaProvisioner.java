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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaName;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaProvisioner;

/**
 * A {@link TenantSchemaProvisioner} that validates the tenant as a schema name, applies a schema once per tenant per
 * process and remembers it.
 *
 * <p>
 * Applying a schema (creating it and running the migrations in it) is idempotent but costs a round of statements, so
 * a tenant provisioned once is not applied again by this instance. Applying runs under a per-tenant lock, so two
 * threads provisioning one tenant at once apply it once. A failure is not remembered: the next call applies the
 * schema again.
 * </p>
 *
 * {@snippet :
 *
 * TenantSchemaProvisioner provisioner = new CachingTenantSchemaProvisioner("public", schema -> migrate(schema));
 *
 * provisioner.provision("acme");
 * }
 *
 * @author Malcolm Rozé
 * @see    FlywayTenantSchemaApplier
 * @since  0.9.0
 */
public final class CachingTenantSchemaProvisioner implements TenantSchemaProvisioner {

    /** The schema no tenant may select. */
    private final String defaultSchema;

    /** Creates a schema and migrates it. */
    private final Consumer<String> applier;

    /** The tenants whose schema this process has applied. */
    private final Set<String> applied = ConcurrentHashMap.newKeySet();

    /** One lock per tenant, so two tenants are applied side by side and one tenant once. */
    private final ConcurrentMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    /**
     * Creates the provisioner.
     *
     * @param defaultSchema the schema every connection rests on, which no tenant may select.
     * @param applier       creates the named schema and migrates it; idempotent.
     */
    public CachingTenantSchemaProvisioner(final String defaultSchema, final Consumer<String> applier) {

        this.defaultSchema = Objects.requireNonNull(defaultSchema, "defaultSchema");
        this.applier = Objects.requireNonNull(applier, "applier");
    }

    @Override
    public void provision(final String tenant) {

        final String schema = TenantSchemaName.of(tenant, defaultSchema);

        if (applied.contains(schema)) {

            return;
        }

        final ReentrantLock lock = locks.computeIfAbsent(schema, key -> new ReentrantLock());
        lock.lock();

        try {

            if (applied.contains(schema)) {

                return;
            }
            applier.accept(schema);
            applied.add(schema);
        } finally {

            lock.unlock();
        }
    }
}
