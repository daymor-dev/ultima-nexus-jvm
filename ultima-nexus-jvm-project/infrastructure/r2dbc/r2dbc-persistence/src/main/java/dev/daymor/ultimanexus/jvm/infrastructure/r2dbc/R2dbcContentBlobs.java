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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.file.BlobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.file.ContentBlobs;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;

/**
 * The ledger of the objects deduplicated files share, kept in a relational table and read through R2DBC.
 *
 * <p>
 * The reactive peer of the blocking {@code JdbcContentBlobs}, with the same table and the same statements: one row
 * per distinct content ({@code content_hash}, the {@code storage_key} of the object holding it and the {@code refs}
 * count of the files sharing it). Each primitive is a single statement, so the database arbitrates every race: two
 * uploads of the same bytes both try to {@code INSERT} the row and the primary key lets exactly one succeed.
 * </p>
 *
 * <p>
 * The ledger of a {@code @TenantScoped} entity's attachment is the tenant's own, so one tenant's upload never shares
 * an object with another's and never learns what the other stores. {@link #rowLevel(DatabaseClient, String,
 * R2dbcTenancy)} keeps one row per tenant and checksum (primary key {@code (tenant_id, content_hash)}) and states the
 * tenant in every statement; {@link #schemaPerTenant(DatabaseClient, String, R2dbcTenancy)} runs on the table of the
 * tenant's own schema, which the routing connection factory selects from the tenant in the subscriber's context. Both
 * read the tenant from that context (else the subscribing thread) and fail closed: with none bound every primitive
 * fails with {@code TenantRequiredException} and no statement runs.
 * </p>
 *
 * {@snippet :
 *
 * Mono<BlobClaim> claim
 *     = R2dbcContentBlobs.rowLevel(client, "track_audio_file_blob", tenancy).claim(checksum, candidateKey);
 * }
 *
 * @author Malcolm Rozé
 * @see    ContentBlobs
 * @since  0.9.0
 */
public final class R2dbcContentBlobs {

    /** What a table name may be: a plain, unquoted SQL identifier. */
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    /** The checksum parameter every statement binds. */
    private static final String CHECKSUM = "checksum";

    /** The storage-key parameter of the creating statement. */
    private static final String STORAGE_KEY = "storageKey";

    /** The tenant parameter of a row-level ledger's statements. */
    private static final String TENANT = "tenant";

    /** The column holding a row-level ledger's tenant. */
    private static final String TENANT_COLUMN = "tenant_id";

    /** Opens the condition of every statement addressing one blob. */
    private static final String WHERE = " WHERE ";

    /** The condition naming one blob by its checksum. */
    private static final String BY_HASH = "content_hash = :checksum";

    /** Opens the statements changing a blob's count. */
    private static final String UPDATE_PREFIX = "UPDATE ";

    /** The statement creating a blob. */
    private final String createSql;

    /** The statement adding a reference. */
    private final String acquireSql;

    /** The statement reading a blob's storage key. */
    private final String keySql;

    /** The statement removing a reference. */
    private final String decrementSql;

    /** The statement removing an unreferenced blob. */
    private final String dropSql;

    /** Runs the statements. */
    private final DatabaseClient client;

    /** Reads the tenant of the subscriber, {@code null} for a ledger no tenant owns. */
    private final @Nullable R2dbcTenancy tenancy;

    /** Whether the table has a tenant column every statement states. */
    private final boolean rowScoped;

    /**
     * Creates the ledger kept in a table no tenant owns.
     *
     * @param client runs the statements.
     * @param table  the ledger table, a plain identifier.
     */
    public R2dbcContentBlobs(final DatabaseClient client, final String table) {

        this(client, table, null, false);
    }

    private R2dbcContentBlobs(
        final DatabaseClient client, final String table, final @Nullable R2dbcTenancy tenancy,
        final boolean rowScoped) {

        this.client = Objects.requireNonNull(client, "client");
        this.tenancy = tenancy;
        this.rowScoped = rowScoped;

        if (!IDENTIFIER.matcher(Objects.requireNonNull(table, "table")).matches()) {

            throw new IllegalArgumentException("The ledger table must be a plain SQL identifier, not: " + table);
        }
        final String scope;
        final String key;
        final String values;

        if (rowScoped) {

            scope = TENANT_COLUMN + " = :tenant AND ";
            key = TENANT_COLUMN + ", content_hash";
            values = ":tenant, :checksum";
        } else {

            scope = "";
            key = "content_hash";
            values = ":checksum";
        }
        this.createSql = "INSERT INTO "
            + table
            + " ("
            + key
            + ", storage_key, refs) VALUES ("
            + values
            + ", :storageKey, 1) ON CONFLICT ("
            + key
            + ") DO NOTHING";
        this.acquireSql = UPDATE_PREFIX + table + " SET refs = refs + 1" + WHERE + scope + BY_HASH;
        this.keySql = "SELECT storage_key FROM " + table + WHERE + scope + BY_HASH;
        this.decrementSql = UPDATE_PREFIX + table + " SET refs = refs - 1" + WHERE + scope + BY_HASH;
        this.dropSql = "DELETE FROM " + table + WHERE + scope + BY_HASH + " AND refs <= 0";
    }

    /**
     * Creates the ledger of one tenant kept in a table shared by every tenant: one row per tenant and checksum.
     *
     * @param  client  runs the statements.
     * @param  table   the ledger table, a plain identifier.
     * @param  tenancy reads the tenant of the subscriber, failing with {@code TenantRequiredException} when none is
     *                 bound.
     * @return         the ledger.
     */
    public static
        R2dbcContentBlobs rowLevel(final DatabaseClient client, final String table, final R2dbcTenancy tenancy) {

        return new R2dbcContentBlobs(client, table, Objects.requireNonNull(tenancy, TENANT), true);
    }

    /**
     * Creates the ledger of one tenant kept in the table of the tenant's own schema.
     *
     * <p>
     * No statement names the tenant: the connection the client borrows is routed to the tenant's schema. Each
     * primitive still reads the tenant first, so a pipeline with no tenant is refused instead of reaching a table of
     * the default schema.
     * </p>
     *
     * @param  client  runs the statements through a connection routed to the tenant's schema.
     * @param  table   the ledger table, a plain identifier.
     * @param  tenancy reads the tenant of the subscriber, failing with {@code TenantRequiredException} when none is
     *                 bound.
     * @return         the ledger.
     */
    public static
        R2dbcContentBlobs schemaPerTenant(final DatabaseClient client, final String table, final R2dbcTenancy tenancy) {

        return new R2dbcContentBlobs(client, table, Objects.requireNonNull(tenancy, TENANT), false);
    }

    /**
     * Settles which object holds the content: creates the ledger row, or takes a reference on the one that exists.
     *
     * @param  checksum     the content's checksum.
     * @param  candidateKey the key the caller stored the bytes under.
     * @return              the claim: the key of the object holding the content, and whether it is the caller's own.
     */
    public Mono<BlobClaim> claim(final String checksum, final String candidateKey) {

        return attempt(checksum, candidateKey, 0);
    }

    private Mono<BlobClaim> attempt(final String checksum, final String candidateKey, final int attempt) {

        if (attempt >= ContentBlobs.CLAIM_ATTEMPTS) {

            return Mono.error(() -> new FileStorageException("Could not settle which object holds the content "
                + checksum
                + " after "
                + ContentBlobs.CLAIM_ATTEMPTS
                + " attempts"));
        }
        return create(checksum, candidateKey).flatMap(created -> {

            if (created) {

                return Mono.just(new BlobClaim(candidateKey, true));
            }
            return acquire(checksum).flatMap(acquired -> {

                if (acquired) {

                    return storageKeyOf(checksum).map(key -> new BlobClaim(key, false))
                        .switchIfEmpty(Mono.defer(() -> attempt(checksum, candidateKey, attempt + 1)));
                }
                return attempt(checksum, candidateKey, attempt + 1);
            });
        });
    }

    /**
     * Gives one reference back and drops the ledger row when none is left.
     *
     * @param  checksum the content's checksum, {@code null} for a file stored before the attachment deduplicated.
     * @return          {@code true} when the object is no longer referenced and its caller must delete it.
     */
    public Mono<Boolean> release(final @Nullable String checksum) {

        if (checksum == null) {

            return Mono.just(true);
        }
        return update(decrementSql, checksum, null).then(update(dropSql, checksum, null).map(rows -> rows == 1));
    }

    private Mono<Boolean> create(final String checksum, final String storageKey) {

        return update(createSql, checksum, storageKey).map(rows -> rows == 1);
    }

    private Mono<Boolean> acquire(final String checksum) {

        return update(acquireSql, checksum, null).map(rows -> rows == 1);
    }

    private Mono<String> storageKeyOf(final String checksum) {

        return parameters(checksum, null).flatMap(parameters -> {

            DatabaseClient.GenericExecuteSpec statement = client.sql(keySql);

            for (final Map.Entry<String, Object> parameter: parameters.entrySet()) {

                statement = statement.bind(parameter.getKey(), parameter.getValue());
            }
            return statement.map(row -> Objects.requireNonNull(row.get(0, String.class))).first();
        });
    }

    // Every statement asks for the tenant first and runs only once it is known.
    private Mono<Long> update(final String sql, final String checksum, final @Nullable String storageKey) {

        return parameters(checksum, storageKey).flatMap(parameters -> {

            DatabaseClient.GenericExecuteSpec statement = client.sql(sql);

            for (final Map.Entry<String, Object> parameter: parameters.entrySet()) {

                statement = statement.bind(parameter.getKey(), parameter.getValue());
            }
            return statement.fetch().rowsUpdated();
        });
    }

    private Mono<Map<String, Object>> parameters(final String checksum, final @Nullable String storageKey) {

        final Map<String, Object> parameters = new HashMap<>();
        parameters.put(CHECKSUM, checksum);

        if (storageKey != null) {

            parameters.put(STORAGE_KEY, storageKey);
        }

        if (tenancy == null) {

            return Mono.just(parameters);
        }
        return tenancy.tenant().map(tenant -> {

            if (rowScoped) {

                parameters.put(TENANT, tenant);
            }
            return parameters;
        });
    }
}
