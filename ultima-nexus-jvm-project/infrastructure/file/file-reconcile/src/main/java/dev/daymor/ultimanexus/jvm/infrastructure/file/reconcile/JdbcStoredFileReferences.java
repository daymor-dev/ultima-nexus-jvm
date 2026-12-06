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

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

/**
 * Reads the file tables of a blocking stack (JPA, Spring Data JDBC, jOOQ) through a Spring {@link JdbcClient}.
 *
 * <p>
 * It reads the generated tables directly with plain SQL, so it sees every row whatever the entity layer would
 * filter (a tenant, an owner), which is what a reconciliation must see. A table is read a page at a time by id,
 * never loaded whole.
 * </p>
 *
 * {@snippet :
 *
 * StoredFileReferences references = new JdbcStoredFileReferences(JdbcClient.create(dataSource));
 * }
 *
 * @author Malcolm Rozé
 * @see    StoredFileReferences
 * @since  0.9.0
 */
public final class JdbcStoredFileReferences implements StoredFileReferences {

    /** The position of the key in a page's columns. */
    private static final int KEY_COLUMN = 3;

    /** The client the tables are read through. */
    private final JdbcClient jdbc;

    /**
     * Creates the reader.
     *
     * @param jdbc the client over the database holding the file tables.
     */
    public JdbcStoredFileReferences(final JdbcClient jdbc) {

        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
    }

    @Override
    public Set<String> referenced(final List<FileKeyTable> tables, final Collection<String> keys) {

        final Collection<String> distinct = FileKeySql.distinct(keys);
        final Set<String> found = new HashSet<>();

        if (distinct.isEmpty()) {

            return found;
        }

        for (final FileKeyTable table: tables) {

            found.addAll(jdbc.sql(FileKeySql.referencedPositional(table, distinct.size()))
                .params(List.copyOf(distinct))
                .query(String.class)
                .list());
        }
        return found;
    }

    @Override
    public boolean recordsNoKey(final List<FileKeyTable> tables) {

        return tables.stream().noneMatch(table -> !jdbc.sql(FileKeySql.anyKey(table)).query().listOfRows().isEmpty());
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

        JdbcClient.StatementSpec statement
            = jdbc.sql(FileKeySql.page(table, last != null)).param("limit", FileKeySql.PAGE_SIZE);

        if (last != null) {

            statement = statement.param("last", last);
        }
        return statement.query((rs, row) -> {

            final Object owner = rs.getObject(2);

            return new PageRow(rs.getObject(1), toText(owner), rs.getString(KEY_COLUMN));
        }).list();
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
    private record PageRow(Object id, @Nullable String owner, String key) {}
}
