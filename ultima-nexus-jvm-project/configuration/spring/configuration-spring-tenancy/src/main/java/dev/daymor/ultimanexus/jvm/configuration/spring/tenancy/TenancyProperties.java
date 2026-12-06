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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Spring-binding wrapper for the framework's multi-tenancy runtime.
 *
 * <p>
 * Bound from {@code ultima-nexus.tenancy.*} application properties. The
 * auto-configuration is opt-in: it activates only when {@link #enabled()}
 * is {@code true}, because enabling multi-tenancy changes the
 * persistence contract (every {@code @TenantScoped} entity's reads and
 * writes scope to the resolved tenant) and must be a conscious decision.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.tenancy.enabled        = true
 * ultima-nexus.tenancy.resolver       = HEADER
 * ultima-nexus.tenancy.header-name    = X-Tenant-Id
 * ultima-nexus.tenancy.claim-name     = tenant_id
 * ultima-nexus.tenancy.strategy       = ROW_LEVEL
 * ultima-nexus.tenancy.default-schema = public
 * }
 *
 * @param  enabled       Master toggle. Default {@code false}: the
 *                       auto-config backs off entirely.
 * @param  resolver      Where the tenant is read from — a request
 *                       {@link Resolver#HEADER} (default) or an
 *                       authentication-token {@link Resolver#CLAIM}.
 * @param  headerName    Header read when {@code resolver = HEADER}.
 *                       Default {@code X-Tenant-Id}.
 * @param  claimName     Token claim read when {@code resolver = CLAIM}.
 *                       Default {@code tenant_id}.
 * @param  strategy      Isolation strategy —
 *                       {@link Strategy#ROW_LEVEL} (default,
 *                       discriminator column) or
 *                       {@link Strategy#SCHEMA} (schema-per-tenant).
 * @param  defaultSchema Schema a pooled connection is reset to on
 *                       release under {@link Strategy#SCHEMA}. Default
 *                       {@code public}.
 * @author               Malcolm Rozé
 * @see                  TenancyAutoConfig
 * @since                0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.tenancy")
public record TenancyProperties(
    boolean enabled, @Nullable Resolver resolver, @Nullable String headerName, @Nullable String claimName,
    @Nullable Strategy strategy, @Nullable String defaultSchema) {

    /** Default tenant header name. */
    public static final String DEFAULT_HEADER_NAME = "X-Tenant-Id";

    /** Default tenant claim name. */
    public static final String DEFAULT_CLAIM_NAME = "tenant_id";

    /** Default schema a released connection is reset to under schema isolation. */
    public static final String DEFAULT_SCHEMA = "public";

    /**
     * Compact constructor applying defaults when fields are absent from
     * the properties source.
     */
    public TenancyProperties {

        if (resolver == null) {

            resolver = Resolver.HEADER;
        }

        if (headerName == null || headerName.isBlank()) {

            headerName = DEFAULT_HEADER_NAME;
        }

        if (claimName == null || claimName.isBlank()) {

            claimName = DEFAULT_CLAIM_NAME;
        }

        if (strategy == null) {

            strategy = Strategy.ROW_LEVEL;
        }

        if (defaultSchema == null || defaultSchema.isBlank()) {

            defaultSchema = DEFAULT_SCHEMA;
        }
    }

    /** The source the tenant identifier is read from. */
    public enum Resolver {

        /** Read the tenant from a request header. */
        HEADER,

        /** Read the tenant from an authentication-token claim. */
        CLAIM
    }

    /** The persistence isolation strategy. */
    public enum Strategy {

        /** All tenants share tables; a discriminator column partitions them. */
        ROW_LEVEL,

        /** Each tenant is routed to its own database schema. */
        SCHEMA
    }
}
