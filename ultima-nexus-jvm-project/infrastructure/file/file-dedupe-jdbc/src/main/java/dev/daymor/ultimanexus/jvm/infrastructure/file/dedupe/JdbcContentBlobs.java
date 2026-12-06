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

package dev.daymor.ultimanexus.jvm.infrastructure.file.dedupe;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.file.ContentBlobs;

/**
 * The {@link ContentBlobs} ledger of one attachment, kept in a relational table.
 *
 * <p>
 * The table has one row per distinct content: the {@code content_hash} that is its primary key, the
 * {@code storage_key} of the object holding the content and the {@code refs} count of the files sharing it. Each
 * primitive is a single statement, so the database arbitrates every race: two uploads of the same bytes both try
 * to {@code INSERT} the row and the primary key lets exactly one succeed, a removal and an upload of the same
 * content meet on the row's count, and the row is deleted only {@code WHERE refs <= 0}. No transaction is
 * needed for correctness, and a statement run inside the caller's transaction commits with it.
 * </p>
 *
 * <p>
 * The creating statement is {@code INSERT … ON CONFLICT DO NOTHING}, the same arbiter the generated
 * current-upload table uses, so it needs a database that supports it (PostgreSQL, H2 in PostgreSQL mode,
 * SQLite). The table name comes from generated code, never from a request, and is checked to be a plain
 * identifier regardless.
 * </p>
 *
 * <p>
 * The ledger of a {@code @TenantScoped} entity's attachment is the tenant's own, because a ledger keyed by the
 * checksum alone would make two tenants uploading the same bytes share one object, and a {@code deduplicated}
 * answer would tell one tenant what another stores (the cross-user deduplication side channel). Two forms close it:
 * {@link #rowLevel(NamedParameterJdbcOperations, String, Supplier)} keeps one row per tenant and checksum
 * (primary key {@code (tenant_id, content_hash)}) and states the tenant in every statement;
 * {@link #schemaPerTenant(NamedParameterJdbcOperations, String, Supplier)} runs on the table of the tenant's own
 * schema, which the routed connection selects. Both fail closed: with no tenant bound the supplier throws
 * {@code TenantRequiredException} and no statement runs.
 * </p>
 *
 * {@snippet :
 *
 * ContentBlobs blobs = new JdbcContentBlobs(jdbc, "track_audio_file_blob");
 *
 * BlobClaim claim = blobs.claim(checksum, candidateKey);
 *
 * ContentBlobs mine = JdbcContentBlobs.rowLevel(jdbc, "track_audio_file_blob", tenantContext::requireTenantId);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JdbcContentBlobs implements ContentBlobs {

    /** What a table name may be: a plain, unquoted SQL identifier. */
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    /** Opens the statements changing a blob's count. */
    private static final String UPDATE = "UPDATE ";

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
    private final NamedParameterJdbcOperations jdbc;

    /** Names the tenant of the unit of work, {@code null} for a ledger no tenant owns. */
    private final @Nullable Supplier<String> tenant;

    /** Whether the table has a tenant column every statement states. */
    private final boolean rowScoped;

    /**
     * Creates the ledger kept in a table no tenant owns.
     *
     * @param jdbc  runs the statements; joins the transaction of the calling thread, if any.
     * @param table the ledger table, a plain identifier.
     */
    public JdbcContentBlobs(final NamedParameterJdbcOperations jdbc, final String table) {

        this(jdbc, table, null, false);
    }

    private JdbcContentBlobs(
        final NamedParameterJdbcOperations jdbc, final String table, final @Nullable Supplier<String> tenant,
        final boolean rowLevel) {

        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.tenant = tenant;
        this.rowScoped = rowLevel;

        if (!IDENTIFIER.matcher(Objects.requireNonNull(table, "table")).matches()) {

            throw new IllegalArgumentException("The ledger table must be a plain SQL identifier, not: " + table);
        }
        final String scope;
        final String key;
        final String values;

        if (rowLevel) {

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
            + ", :storageKey, 1)"
            + " ON CONFLICT ("
            + key
            + ") DO NOTHING";
        this.acquireSql = UPDATE + table + " SET refs = refs + 1" + WHERE + scope + BY_HASH;
        this.keySql = "SELECT storage_key FROM " + table + WHERE + scope + BY_HASH;
        this.decrementSql = UPDATE + table + " SET refs = refs - 1" + WHERE + scope + BY_HASH;
        this.dropSql = "DELETE FROM " + table + WHERE + scope + BY_HASH + " AND refs <= 0";
    }

    /**
     * Creates the ledger of one tenant kept in a table shared by every tenant: one row per tenant and checksum.
     *
     * <p>
     * The table has a {@code tenant_id} column and the primary key {@code (tenant_id, content_hash)}; every
     * statement states the tenant the supplier names, so one tenant's upload never finds, counts or releases
     * another's.
     * </p>
     *
     * @param  jdbc   runs the statements; joins the transaction of the calling thread, if any.
     * @param  table  the ledger table, a plain identifier.
     * @param  tenant names the tenant of the unit of work, refusing with {@code TenantRequiredException} when none is
     *                bound.
     * @return        the ledger.
     */
    public static JdbcContentBlobs rowLevel(
        final NamedParameterJdbcOperations jdbc, final String table, final Supplier<String> tenant) {

        return new JdbcContentBlobs(jdbc, table, Objects.requireNonNull(tenant, TENANT), true);
    }

    /**
     * Creates the ledger of one tenant kept in the table of the tenant's own schema.
     *
     * <p>
     * No statement names the tenant: the connection the operations borrow is routed to the tenant's schema, which
     * holds that tenant's ledger alone. Each statement still asks the supplier first, so a unit of work with no
     * tenant is refused with {@code TenantRequiredException} instead of reaching a table of the default schema.
     * </p>
     *
     * @param  jdbc   runs the statements through a connection routed to the tenant's schema.
     * @param  table  the ledger table, a plain identifier.
     * @param  tenant names the tenant of the unit of work, refusing with {@code TenantRequiredException} when none is
     *                bound.
     * @return        the ledger.
     */
    public static JdbcContentBlobs schemaPerTenant(
        final NamedParameterJdbcOperations jdbc, final String table, final Supplier<String> tenant) {

        return new JdbcContentBlobs(jdbc, table, Objects.requireNonNull(tenant, TENANT), false);
    }

    @Override
    public boolean create(final String checksum, final String storageKey) {

        final Map<String, Object> parameters = parameters(checksum);
        parameters.put(STORAGE_KEY, storageKey);
        return jdbc.update(createSql, parameters) == 1;
    }

    @Override
    public boolean acquire(final String checksum) {

        return jdbc.update(acquireSql, parameters(checksum)) == 1;
    }

    @Override
    public Optional<String> storageKeyOf(final String checksum) {

        final List<String> keys = jdbc.queryForList(keySql, parameters(checksum), String.class);

        return keys.stream().findFirst();
    }

    @Override
    public void decrement(final String checksum) {

        jdbc.update(decrementSql, parameters(checksum));
    }

    @Override
    public boolean dropIfUnreferenced(final String checksum) {

        return jdbc.update(dropSql, parameters(checksum)) == 1;
    }

    // The tenant is asked for before anything runs, and only a row-level table states it.
    private Map<String, Object> parameters(final String checksum) {

        final Map<String, Object> parameters = new HashMap<>();
        parameters.put(CHECKSUM, checksum);

        if (tenant != null) {

            final String bound = tenant.get();

            if (rowScoped) {

                parameters.put(TENANT, bound);
            }
        }
        return parameters;
    }
}
