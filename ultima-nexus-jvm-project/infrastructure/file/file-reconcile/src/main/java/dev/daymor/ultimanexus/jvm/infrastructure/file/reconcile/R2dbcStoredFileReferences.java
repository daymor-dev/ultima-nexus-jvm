/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.time.Duration;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;

/**
 * Reads the file tables of a reactive stack (R2DBC) through a Spring {@link DatabaseClient}.
 *
 * <p>
 * A reconciliation is an administrator's job run from a command or a scheduled task, never on an event-loop thread,
 * so this reader waits for each answer (bounded by a timeout) and exposes the same blocking surface as its JDBC
 * twin. It reads the generated tables directly with plain SQL, so it sees every row whatever the entity layer would
 * filter, a page at a time by id, never loading a table whole.
 * </p>
 *
 * {@snippet :
 *
 * StoredFileReferences references = new R2dbcStoredFileReferences(DatabaseClient.create(connectionFactory));
 * }
 *
 * @author Malcolm Rozé
 * @see    StoredFileReferences
 * @since  0.9.0
 */
public final class R2dbcStoredFileReferences implements StoredFileReferences {

    /** How long one query may take. */
    private static final Duration QUERY_TIMEOUT = Duration.ofMinutes(1);

    /** The client the tables are read through. */
    private final DatabaseClient database;

    /** Names the tenant bound to the calling thread, {@code null} when none is. */
    private final Supplier<@Nullable String> tenant;

    /**
     * Creates the reader.
     *
     * @param database the client over the database holding the file tables.
     */
    public R2dbcStoredFileReferences(final DatabaseClient database) {

        this(database, () -> null);
    }

    /**
     * Creates a reader that carries the calling thread's tenant into the context of every query it runs.
     *
     * <p>
     * A command-line reconciliation of tenant schemas binds each tenant to its own thread and blocks on the queries;
     * the reactive connection factory selects the tenant's schema from the context of the pipeline, which a blocking
     * call from a plain thread would otherwise leave empty.
     * </p>
     *
     * @param database the client over the database holding the file tables.
     * @param tenant   names the tenant bound to the calling thread, {@code null} when none is.
     */
    public R2dbcStoredFileReferences(final DatabaseClient database, final Supplier<@Nullable String> tenant) {

        this.database = Objects.requireNonNull(database, "database");
        this.tenant = Objects.requireNonNull(tenant, "tenant");
    }

    @Override
    public Set<String> referenced(final List<FileKeyTable> tables, final Collection<String> keys) {

        final Collection<String> distinct = FileKeySql.distinct(keys);
        final Set<String> found = new HashSet<>();

        if (distinct.isEmpty()) {

            return found;
        }

        for (final FileKeyTable table: tables) {

            final List<String> hits = database.sql(FileKeySql.referencedNamed(table))
                .bind("keys", List.copyOf(distinct))
                .map(row -> row.get(0, String.class))
                .all()
                .collectList()
                .contextWrite(this::withTenant)
                .block(QUERY_TIMEOUT);

            if (hits != null) {

                found.addAll(hits);
            }
        }
        return found;
    }

    @Override
    public boolean recordsNoKey(final List<FileKeyTable> tables) {

        return tables.stream()
            .noneMatch(table -> Boolean.TRUE.equals(database.sql(FileKeySql.anyKey(table))
                .map(row -> true)
                .first()
                .hasElement()
                .contextWrite(this::withTenant)
                .block(QUERY_TIMEOUT)));
    }

    @Override
    public void forEachRow(final FileKeyTable table, final Consumer<FileKeyRow> consumer) {

        @Nullable
        Object last = null;

        while (true) {

            final List<PageRow> page = readPage(table, last);

            rowsOf(table, page).forEach(consumer);

            if (page.size() < FileKeySql.PAGE_SIZE) {

                return;
            }
            last = page.get(page.size() - 1).id();
        }
    }

    private List<PageRow> readPage(final FileKeyTable table, final @Nullable Object last) {

        DatabaseClient.GenericExecuteSpec statement
            = database.sql(FileKeySql.page(table, last != null)).bind("limit", FileKeySql.PAGE_SIZE);

        if (last != null) {

            statement = statement.bind("last", last);
        }
        final List<PageRow> page = statement.map(row -> {

            final Object owner = row.get(1);

            return new PageRow(Objects.requireNonNull(row.get(0)), toText(owner), row.get(2, String.class));
        }).all().collectList().contextWrite(this::withTenant).block(QUERY_TIMEOUT);

        return Objects.requireNonNullElse(page, List.of());
    }

    private Context withTenant(final Context context) {

        final @Nullable String bound = tenant.get();

        if (bound == null || bound.isBlank()) {

            return context;
        }
        return context.put(TenantPropagation.CONTEXT_KEY, bound);
    }

    private static List<FileKeyRow> rowsOf(final FileKeyTable table, final List<PageRow> page) {

        return page.stream()
            .map(row -> new FileKeyRow(table, String.valueOf(row.id()), row.owner(), row.key()))
            .toList();
    }

    private static @Nullable String toText(final @Nullable Object value) {

        if (value == null) {

            return null;
        }
        return value.toString();
    }

    /**
     * One row of a page.
     *
     * @param id    the row's identity as the database returned it.
     * @param owner the owner's identity as text.
     * @param key   the storage key.
     */
    private record PageRow(Object id, @Nullable String owner, @Nullable String key) {}
}
