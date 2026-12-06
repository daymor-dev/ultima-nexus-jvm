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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Enables multi-tenancy on the generated entity.
 *
 * <p>
 * When present, every read and write of the entity's rows is confined to
 * the tenant the request resolved. On JPA the generated entity includes a
 * {@code tenantId} column via Hibernate 7's {@code @TenantId}, and
 * Hibernate filters every query by it (or, under {@code SCHEMA}, routes
 * the connection to the tenant's schema). On Spring Data JDBC and jOOQ
 * under {@code ROW_LEVEL} the generated entity maps an insert-only
 * {@code tenant_id} column and the generated adapter states the tenant in
 * every statement it runs, refusing a request that names no tenant (R2DBC does the same). Under
 * {@code SCHEMA} the framework routes every connection (JPA, Spring Data
 * JDBC, jOOQ and R2DBC alike) to the schema named after the tenant, which
 * must be a plain lower-case identifier that names no shared schema, and
 * the generated adapter refuses any statement while no tenant is bound.
 * Unique constraints of a row-level entity are unique per tenant.
 * </p>
 *
 * <p>
 * On R2DBC, and so on the reactive transports, the generated entity maps the same
 * insert-only {@code tenant_id} column under {@code ROW_LEVEL}, and every statement of the generated adapter states
 * the tenant of the pipeline that subscribes it, read from the Reactor context and failing closed when none is bound.
 * On a store-free entity the scope is a compile-time error: nothing there confines the rows, and the scope would
 * be accepted while every read spanned every tenant.
 * </p>
 *
 * <p>
 * The {@code @StoreFile} attachment routes of a tenant-scoped entity, under either strategy and with
 * {@code dedupe = Dedupe.CHECKSUM}, read the row through its tenant-confined by-id read first, so another
 * tenant's row answers {@code 404}; the entity must offer {@code FIND_BY_ID}. Every object is stored under its
 * tenant's key prefix and the deduplication ledger is the tenant's own, so no two tenants share an object or
 * learn what the other stores; under {@code SCHEMA} the file tables and the ledger live in each tenant's schema,
 * and {@code files reconcile} visits each tenant of the {@code TenantDirectory}.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @TenantScoped
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface TenantScoped {

    /**
     * The multi-tenancy strategy.
     *
     * <p>
     * {@code "ROW_LEVEL"} (default): discriminator column per
     * table. {@code "SCHEMA"}: separate database schema per
     * tenant, named after the tenant and provisioned by
     * {@code TenantSchemaProvisioner}.
     * </p>
     *
     * @return the strategy name
     */
    String strategy() default "ROW_LEVEL";
}
