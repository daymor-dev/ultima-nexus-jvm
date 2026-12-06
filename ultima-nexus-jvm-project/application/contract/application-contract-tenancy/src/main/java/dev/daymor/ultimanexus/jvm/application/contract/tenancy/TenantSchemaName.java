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

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;

/**
 * Turns a tenant identifier into the name of the tenant's own database schema, or refuses it.
 *
 * <p>
 * Under {@link TenantStrategy#SCHEMA} the identifier a request names selects a schema, so it is validated before it
 * reaches a connection: a plain SQL identifier of at most 63 characters (PostgreSQL's limit), never the application's
 * default schema and never a schema every tenant shares ({@code public}, {@code information_schema}, anything
 * starting with {@code pg_}). Without this check a caller choosing its tenant by header could name {@code public}
 * and read the shared schema, or {@code pg_catalog} and reach the catalogs. The identifier is used as given, never
 * transformed, so two identifiers never select one schema. Upper-case letters are refused outright: PostgreSQL folds
 * an unquoted schema name to lower case, so {@code ACME} and {@code acme} would otherwise select one schema and one
 * tenant would read the other's rows.
 * </p>
 *
 * {@snippet :
 *
 * String schema = TenantSchemaName.of("acme", "public"); // "acme"
 *
 * TenantSchemaName.of("public", "public"); // throws InvalidTenantException
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantStrategy#SCHEMA
 * @since  0.9.0
 */
public final class TenantSchemaName {

    /** The longest identifier PostgreSQL keeps whole. */
    private static final int MAX_LENGTH = 63;

    /** A plain lower-case identifier: a letter or underscore, then letters, digits and underscores. */
    private static final Pattern PLAIN = Pattern.compile("[a-z_][a-z0-9_]{0,62}");

    /** The prefix PostgreSQL reserves for its own schemas. */
    private static final String SYSTEM_PREFIX = "pg_";

    /** The schemas of the database itself, shared by every tenant. */
    private static final String PUBLIC = "public";

    /** The schema of the SQL standard's information views. */
    private static final String INFORMATION_SCHEMA = "information_schema";

    private TenantSchemaName() {

        // Not instantiable
    }

    /**
     * Returns the schema a tenant's rows live in.
     *
     * @param  tenant                 the tenant identifier the request resolved.
     * @param  defaultSchema          the schema every connection rests on, which no tenant may select.
     * @return                        the schema name, equal to the tenant identifier.
     * @throws InvalidTenantException when the identifier is not a plain name, or names a shared schema; the message
     *                                never repeats the identifier.
     */
    public static String of(final String tenant, final String defaultSchema) {

        Objects.requireNonNull(tenant, "tenant");
        Objects.requireNonNull(defaultSchema, "defaultSchema");

        if (tenant.length() > MAX_LENGTH || !PLAIN.matcher(tenant).matches()) {

            throw new InvalidTenantException(
                "The tenant is not a valid schema name: it must be at most 63 lower-case letters, digits and "
                    + "underscores, starting with a letter or an underscore");
        }

        if (defaultSchema.toLowerCase(Locale.ROOT).equals(tenant)
            || PUBLIC.equals(tenant)
            || INFORMATION_SCHEMA.equals(tenant)
            || tenant.startsWith(SYSTEM_PREFIX)) {

            throw new InvalidTenantException(
                "The tenant names a schema that every tenant shares, so it cannot be " + "a tenant's own");
        }
        return tenant;
    }
}
