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

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The idempotent statements provisioning the pgvector extension, the table and
 * the index.
 *
 * <p>
 * The table keeps the model, the tenant and the id as its key, so the same
 * document id may exist once per model and tenant; a shared document has the
 * empty tenant. The table is created as it first shipped and then given the
 * tenant column and the wider key by a guarded block, the same two steps a
 * migration chain applies; on a table that has them the block does nothing,
 * and a table made before them keeps every row, each becoming shared. {@code CREATE EXTENSION} needs a role allowed to
 * create it (a superuser, or one allowed to create trusted extensions);
 * where the application's role is not, run the statements from a migration
 * under a privileged role and switch the initializer off.
 * </p>
 *
 * {@snippet :
 *
 * List<String> statements = PgVectorSchema.statements(settings);
 *
 * String migration = PgVectorSchema.script(settings);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PgVectorSchema {

    private PgVectorSchema() {

        // Not instantiable
    }

    /**
     * The message explaining that the extension could not be provisioned.
     *
     * @param  settings the table shape.
     * @return          the diagnostic, naming what to run and under which role.
     */
    public static String missingExtensionMessage(final PgVectorSettings settings) {

        return "The PostgreSQL 'vector' extension is not installed, so the pgvector table '%s' cannot be used. "
            .formatted(settings.table())
            + "Use a database image that ships pgvector (such as pgvector/pgvector) and run "
            + "CREATE EXTENSION vector under a role allowed to create it, or let the application's role do it";
    }

    /**
     * The message explaining that the database is not PostgreSQL.
     *
     * @param  product the database product name the driver reported.
     * @return         the diagnostic.
     */
    public static String unsupportedDatabaseMessage(final String product) {

        return "The pgvector store supports PostgreSQL only but the database is '%s'. ".formatted(product)
            + "Point the application at a PostgreSQL database with the vector extension, or leave "
            + "ultima-nexus.ai.pgvector.enabled unset and provide another VectorStorePort";
    }

    /**
     * Renders the provisioning statements as one SQL script, each statement
     * ended by a semicolon, ready to paste into an application migration.
     *
     * @param  settings the table shape.
     * @return          the script.
     */
    public static String script(final PgVectorSettings settings) {

        return statements(settings).stream().collect(Collectors.joining(";\n", "", ";\n"));
    }

    /**
     * Builds the provisioning statements in execution order.
     *
     * @param  settings the table shape.
     * @return          the statements, each safe to run again.
     */
    public static List<String> statements(final PgVectorSettings settings) {

        final String table = settings.table();
        final List<String> statements = new ArrayList<>();
        statements.add("CREATE EXTENSION IF NOT EXISTS vector");
        statements.add("CREATE TABLE IF NOT EXISTS %s (id text NOT NULL, model text NOT NULL, content text NOT NULL, "
            .formatted(table)
            + "metadata jsonb NOT NULL DEFAULT '{}'::jsonb, embedding vector(%d) NOT NULL, "
                .formatted(settings.dimension())
            + "PRIMARY KEY (model, id))");
        final String operatorClass = settings.metric().operatorClass();

        switch (settings.index()) {

            case HNSW -> statements.add("CREATE INDEX IF NOT EXISTS %s_embedding_idx ON %s USING hnsw (embedding %s)"
                .formatted(table, table, operatorClass));
            case IVFFLAT -> statements
                .add("CREATE INDEX IF NOT EXISTS %s_embedding_idx ON %s USING ivfflat ".formatted(table, table)
                    + "(embedding %s)".formatted(operatorClass));
            default -> {

                // No index: every search is an exact scan
            }
        }
        statements.add(tenantColumn(table));
        return List.copyOf(statements);
    }

    // The table was first shipped without a tenant, and a migration a database applied is never edited, so the column
    // and the wider key are a guarded block of their own, a no-op on a table that has them. The table name is a
    // validated plain identifier, so it is safe inside the quoted literals of the block.
    private static String tenantColumn(final String table) {

        return ("DO $$ BEGIN IF NOT EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid = to_regclass('%1$s') "
            + "AND attname = 'tenant' AND NOT attisdropped) THEN "
            + "ALTER TABLE %1$s ADD COLUMN tenant text NOT NULL DEFAULT ''; "
            + "EXECUTE format('ALTER TABLE %1$s DROP CONSTRAINT %%I', (SELECT conname FROM pg_constraint "
            + "WHERE conrelid = to_regclass('%1$s') AND contype = 'p')); "
            + "ALTER TABLE %1$s ADD PRIMARY KEY (model, tenant, id); END IF; END $$").formatted(table);
    }
}
