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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.hibernate.boot.ResourceStreamLocator;
import org.hibernate.boot.model.relational.SimpleAuxiliaryDatabaseObject;
import org.hibernate.boot.spi.AdditionalMappingContributions;
import org.hibernate.boot.spi.AdditionalMappingContributor;
import org.hibernate.boot.spi.InFlightMetadataCollector;
import org.hibernate.boot.spi.MetadataBuildingContext;
import org.hibernate.mapping.Column;
import org.hibernate.mapping.PersistentClass;
import org.hibernate.mapping.Table;
import org.jspecify.annotations.Nullable;

/**
 * Emits PostgreSQL {@code GIN} index DDL for every entity column
 * whose {@code columnDefinition} declares a {@code tsvector} type.
 *
 * <p>
 * The standard JPA {@link jakarta.persistence.Index#options()}
 * attribute appends its SQL fragment AFTER the column list, which
 * produces an invalid {@code CREATE INDEX ... (column) USING GIN}
 * statement (PostgreSQL requires {@code USING method} BEFORE the
 * column list). To work around that, the framework's annotation
 * processor no longer emits {@code @Index(options = "USING GIN")};
 * instead, this contributor scans the in-flight metadata for
 * {@code tsvector}-typed columns and registers a hand-written
 * {@link SimpleAuxiliaryDatabaseObject} per match. The auxiliary
 * object's {@code CREATE INDEX} SQL is well-formed PostgreSQL.
 * </p>
 *
 * <p>
 * Discovered automatically by Hibernate via the
 * {@code META-INF/services/org.hibernate.boot.spi.AdditionalMappingContributor}
 * service file. The contribution is inert for entities without a
 * {@code tsvector} column.
 * </p>
 *
 * <p>
 * The DDL is scoped to the PostgreSQL dialect family so non-PG
 * targets (H2, etc.) skip the {@code CREATE INDEX ... USING GIN}
 * emission entirely.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SimpleAuxiliaryDatabaseObject
 * @since  0.9.0
 */
public final class FullTextSearchAdditionalMappingContributor implements AdditionalMappingContributor {

    /** Substring used to detect a {@code tsvector}-typed column definition (case-insensitive). */
    private static final String TSVECTOR_MARKER = "tsvector";

    /** PostgreSQL index method registered for the {@code tsvector} column. */
    private static final String GIN_METHOD = "GIN";

    /** Index-name prefix used to derive a deterministic identifier per table. */
    private static final String INDEX_NAME_PREFIX = "idx_";

    /** Dialect scopes restricting the DDL to PostgreSQL family dialects. */
    private static final Set<String> POSTGRES_DIALECT_SCOPES = Set.of("PostgreSQLDialect", "PostgresPlusDialect");

    /** Stable contributor name surfaced in Hibernate's contribution graph. */
    private static final String CONTRIBUTOR_NAME = "ultima-nexus-fts";

    @Override
    public String getContributorName() {

        return CONTRIBUTOR_NAME;
    }

    @Override
    public void contribute(
        final AdditionalMappingContributions contributions, final InFlightMetadataCollector metadata,
        final ResourceStreamLocator resourceStreamLocator, final MetadataBuildingContext buildingContext) {

        final List<Table> tables = new ArrayList<>(metadata.getEntityBindingMap().size());

        for (final PersistentClass persistentClass: metadata.getEntityBindingMap().values()) {

            tables.add(persistentClass.getTable());
        }
        registerTsvectorIndexes(contributions, tables);
    }

    /**
     * Visits each supplied table and contributes a GIN index
     * auxiliary database object for every {@code tsvector}-typed
     * column found.
     *
     * @param contributions the contribution facade.
     * @param tables        the in-flight metadata tables to scan.
     */
    static void registerTsvectorIndexes(
        final AdditionalMappingContributions contributions, final Iterable<? extends Table> tables) {

        for (final Table table: tables) {

            for (final Column column: table.getColumns()) {

                if (!isTsvectorColumn(column)) {

                    continue;
                }
                contributions.contributeAuxiliaryDatabaseObject(buildGinIndex(table, column));
            }
        }
    }

    private static boolean isTsvectorColumn(final Column column) {

        final String sqlType = column.getSqlType();
        return sqlType != null && sqlType.toLowerCase(Locale.ROOT).contains(TSVECTOR_MARKER);
    }

    private static SimpleAuxiliaryDatabaseObject buildGinIndex(final Table table, final Column column) {

        final String tableName = table.getName();
        final String columnName = column.getName();
        final String indexName = INDEX_NAME_PREFIX + tableName + '_' + columnName;
        final String createSql = buildCreateIndexSql(indexName, tableName, columnName);
        final String dropSql = buildDropIndexSql(indexName);
        return new SimpleAuxiliaryDatabaseObject(POSTGRES_DIALECT_SCOPES, table.getCatalog(), table.getSchema(),
            new String[] {
                createSql
            }, new String[] {
                dropSql
            });
    }

    private static String buildCreateIndexSql(final String indexName, final String tableName, final String columnName) {

        return "create index if not exists "
            + indexName
            + " on "
            + tableName
            + " using "
            + GIN_METHOD
            + " ("
            + columnName
            + ")";
    }

    private static String buildDropIndexSql(final String indexName) {

        return "drop index if exists " + indexName;
    }

    /**
     * Returns the deterministic GIN index name for a given table and
     * column. Exposed so the annotation processor and tests can refer
     * to the same identifier as the runtime-emitted DDL.
     *
     * @param  tableName  the snake_case table name.
     * @param  columnName the snake_case column name.
     * @return            the index identifier (e.g.
     *                    {@code idx_searchable_article_search_vector}).
     */
    public static String indexName(final @Nullable String tableName, final @Nullable String columnName) {

        return INDEX_NAME_PREFIX + tableName + '_' + columnName;
    }
}
