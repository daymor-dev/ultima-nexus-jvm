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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorCatalogPort;

/**
 * The named-parameter statements the pgvector store runs.
 *
 * <p>
 * Every statement uses {@code :name} parameters, which both Spring's
 * {@code NamedParameterJdbcTemplate} and R2DBC's {@code DatabaseClient}
 * understand, so the two adapters run the same text. A search is restricted to
 * the row's model, ordered by the raw distance so an index can serve it, and
 * only then filtered by the similarity floor.
 * </p>
 *
 * <p>
 * Every statement is confined to one tenant: a row is identified by its model,
 * its tenant and its id, and every read, write and delete binds
 * {@link #TENANT}. A shared row, one of no tenant, is stored under
 * {@link #SHARED}, so a statement for the shared rows never reaches a
 * tenant's row and a statement for a tenant never reaches another's.
 * </p>
 *
 * {@snippet :
 *
 * PgVectorSql sql = new PgVectorSql(settings);
 *
 * String search = sql.search();
 * }
 *
 * @author Malcolm Rozé
 * @see    PgVectorSettings
 * @since  0.9.0
 */
public final class PgVectorSql {

    /** The parameter holding the row id. */
    public static final String ID = "id";

    /** The parameter holding the embedding model. */
    public static final String MODEL = "model";

    /** The parameter holding the tenant of the rows, {@link #SHARED} for the shared rows. */
    public static final String TENANT = "tenant";

    /** The tenant column value of a shared row, one that belongs to no tenant. */
    public static final String SHARED = "";

    /** The parameter holding the document text. */
    public static final String CONTENT = "content";

    /** The parameter holding the metadata JSON. */
    public static final String METADATA = "metadata";

    /** The parameter holding the vector literal. */
    public static final String EMBEDDING = "embedding";

    /** The parameter holding the maximum number of hits. */
    public static final String TOP_K = "topK";

    /** The parameter holding the minimum similarity. */
    public static final String THRESHOLD = "threshold";

    /** The parameter holding the ids to delete or read. */
    public static final String IDS = "ids";

    /** The parameter holding the last id of the previous page. */
    public static final String AFTER = "after";

    /** The parameter holding the size of a page. */
    public static final String LIMIT = "limit";

    /** Counts the installed pgvector extensions; zero means the extension is missing. */
    public static final String EXTENSION_COUNT = "SELECT count(*) FROM pg_extension WHERE extname = 'vector'";

    /** The statements for one table. */
    private final PgVectorSettings settings;

    /**
     * Creates the statements for a table.
     *
     * @param settings the table shape.
     */
    public PgVectorSql(final PgVectorSettings settings) {

        this.settings = settings;
    }

    /**
     * The value of the tenant column for a tenant.
     *
     * {@snippet :
     *
     * String column = PgVectorSql.tenantValue(document.tenant());
     * }
     *
     * @param  tenant the tenant, {@code null} for a shared row.
     * @return        the tenant, or {@link #SHARED}.
     */
    public static String tenantValue(final @Nullable String tenant) {

        if (tenant == null) {

            return SHARED;
        }
        return tenant;
    }

    /**
     * Inserts a row or replaces the content, metadata and vector of the row
     * with the same model, tenant and id.
     *
     * @return the upsert statement.
     */
    public String upsert() {

        return ("INSERT INTO %s (id, model, tenant, content, metadata, embedding) VALUES (:id, :model, :tenant, "
            + ":content, CAST(:metadata AS jsonb), CAST(:embedding AS vector)) ON CONFLICT (model, tenant, id) "
            + "DO UPDATE SET content = EXCLUDED.content, metadata = EXCLUDED.metadata, embedding = EXCLUDED.embedding")
            .formatted(settings.table());
    }

    /**
     * Selects the {@code topK} nearest shared rows of the model with their
     * similarity, best first, dropping those below the threshold.
     *
     * @return the search statement, selecting {@code id}, {@code content},
     *         {@code metadata} (as text) and {@code score}.
     */
    public String search() {

        return search(MetadataFilter.none()).sql();
    }

    /**
     * Selects the {@code topK} nearest rows of the model that meet a metadata
     * filter, best first, dropping those below the threshold.
     *
     * <p>
     * The filter is part of the ranked selection, so the {@code topK} rows are
     * the nearest among the rows that qualify, not the nearest overall
     * filtered afterwards. An approximate index applies a filter, the tenant
     * included, after its scan; run {@link #iterativeScan()} first so the
     * index keeps scanning until enough rows qualify.
     * </p>
     *
     * @param  filter the tenant and the metadata conditions every row must meet.
     * @return        the statement and its model, tenant and metadata parameters; the caller binds
     *                {@code embedding}, {@code topK} and {@code threshold}.
     */
    public Query search(final MetadataFilter filter) {

        final Query where = where(filter);
        final String distance = "embedding %s CAST(:embedding AS vector)".formatted(settings.metric().operator());
        return new Query(
            ("SELECT id, content, metadata, score FROM (SELECT id, content, CAST(metadata AS text) AS metadata, "
                + "%s AS score FROM %s WHERE %s ORDER BY %s LIMIT :topK) ranked WHERE score >= :threshold "
                + "ORDER BY score DESC").formatted(settings.metric().similarity(distance), settings.table(),
                    where.sql(), distance),
            where.parameters());
    }

    /**
     * The statement that lets the index of the table keep scanning until a
     * filtered search has enough rows (pgvector 0.8 or later).
     *
     * <p>
     * Every search filters by model and tenant, so every search on a table
     * with an approximate index runs it. It is {@code SET LOCAL}, so it holds
     * for the surrounding transaction only. HNSW keeps the exact distance order; IVFFlat only offers a relaxed
     * order. A table without an approximate index scans exactly and needs
     * nothing.
     * </p>
     *
     * @return the statement, empty when the table has no approximate index.
     */
    public Optional<String> iterativeScan() {

        return switch (settings.index()) {

            case HNSW -> Optional.of("SET LOCAL hnsw.iterative_scan = strict_order");
            case IVFFLAT -> Optional.of("SET LOCAL ivfflat.iterative_scan = relaxed_order");
            case NONE -> Optional.empty();
        };
    }

    /**
     * Deletes the rows of the model and tenant with the given ids.
     *
     * @return the delete statement, binding {@link #MODEL}, {@link #TENANT} and {@link #IDS}.
     */
    public String delete() {

        return "DELETE FROM %s WHERE model = :model AND tenant = :tenant AND id IN (:ids)".formatted(settings.table());
    }

    /**
     * Selects the ids of the rows of the model that match the filter.
     *
     * @param  filter the metadata filter.
     * @return        the statement and its parameters, ordered by id.
     */
    public Query listIds(final MetadataFilter filter) {

        final Query where = where(filter);
        return new Query("SELECT id FROM %s WHERE %s ORDER BY id".formatted(settings.table(), where.sql()),
            where.parameters());
    }

    /**
     * Selects one page of the ids of the rows of the model that match the filter, after a given id.
     *
     * {@snippet :
     *
     * PgVectorSql.Query page = sql.listIds(MetadataFilter.none(), "doc-0042", 500);
     * }
     *
     * @param  filter                   the metadata filter.
     * @param  after                    the last id of the previous page, {@code null} for the first page.
     * @param  limit                    the page size, between 1 and {@link VectorCatalogPort#MAX_PAGE}.
     * @return                          the statement and its parameters, ordered by id.
     * @throws IllegalArgumentException when the limit is out of range.
     */
    public Query listIds(final MetadataFilter filter, final @Nullable String after, final int limit) {

        if (limit < 1 || limit > VectorCatalogPort.MAX_PAGE) {

            throw new IllegalArgumentException(
                "A page holds between 1 and " + VectorCatalogPort.MAX_PAGE + " ids, not " + limit);
        }

        final Query where = where(filter);
        final Map<String, Object> parameters = where.parameters();
        String clause = where.sql();

        if (after != null) {

            clause += " AND id > :" + AFTER;
            parameters.put(AFTER, after);
        }
        parameters.put(LIMIT, limit);
        return new Query("SELECT id FROM %s WHERE %s ORDER BY id LIMIT :%s".formatted(settings.table(), clause, LIMIT),
            parameters);
    }

    /**
     * Selects the id and the metadata of the rows of the model and tenant with the given ids.
     *
     * {@snippet :
     *
     * String statement = sql.metadataOf(List.of("doc-1"));
     * }
     *
     * @param  ids                      the ids, at most {@link VectorCatalogPort#MAX_PAGE}.
     * @return                          the statement, binding {@link #MODEL}, {@link #TENANT} and {@link #IDS}.
     * @throws IllegalArgumentException when more ids are given.
     */
    public String metadataOf(final List<String> ids) {

        if (ids.size() > VectorCatalogPort.MAX_PAGE) {

            throw new IllegalArgumentException(
                "At most " + VectorCatalogPort.MAX_PAGE + " ids are read at once, not " + ids.size());
        }
        return ("SELECT id, CAST(metadata AS text) AS metadata FROM %s WHERE model = :model AND tenant = :tenant "
            + "AND id IN (:ids)").formatted(settings.table());
    }

    /**
     * Counts the rows of the model that match the filter.
     *
     * @param  filter the metadata filter.
     * @return        the statement and its parameters.
     */
    public Query count(final MetadataFilter filter) {

        final Query where = where(filter);
        return new Query("SELECT count(*) FROM %s WHERE %s".formatted(settings.table(), where.sql()),
            where.parameters());
    }

    private Query where(final MetadataFilter filter) {

        final Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put(MODEL, settings.model());
        parameters.put(TENANT, tenantValue(filter.tenant()));

        final StringJoiner clause = new StringJoiner(" AND ");
        clause.add("model = :model");
        clause.add("tenant = :tenant");
        int position = 0;

        for (final MetadataFilter.Condition condition: filter.conditions()) {

            final String key = "metadataKey" + position;
            final String value = "metadataValue" + position;
            parameters.put(key, condition.key());

            if (condition.value() != null) {

                parameters.put(value, condition.value());
            }
            clause.add(switch (condition.operator()) {

                case EQUALS -> "(metadata ->> CAST(:%s AS text)) = CAST(:%s AS text)".formatted(key, value);
                case NOT_EQUALS
                    -> "(metadata ->> CAST(:%s AS text)) IS DISTINCT FROM CAST(:%s AS text)".formatted(key, value);
                case EXISTS -> "jsonb_exists(metadata, CAST(:%s AS text))".formatted(key);
                case MISSING -> "NOT jsonb_exists(metadata, CAST(:%s AS text))".formatted(key);
            });
            position++;
        }
        return new Query(clause.toString(), parameters);
    }

    /**
     * A statement with the named parameters it needs. Metadata keys and values
     * are always bound, never concatenated into the text.
     *
     * @param sql        the statement text.
     * @param parameters the parameter values by name.
     */
    public record Query(String sql, Map<String, Object> parameters) {

        /**
         * Copies the parameters.
         *
         * @param sql        the statement text.
         * @param parameters the parameter values by name.
         */
        public Query {

            parameters = new LinkedHashMap<>(parameters);
        }

        @Override
        public Map<String, Object> parameters() {

            return new LinkedHashMap<>(parameters);
        }
    }
}
