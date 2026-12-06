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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

/**
 * An in-memory set of file tables that records how many keys each question was asked about.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FakeReferences implements StoredFileReferences {

    /** What every row's owner id starts with. */
    static final String OWNER_PREFIX = "owner-";

    /** The rows of each table. */
    private final Map<FileKeyTable, List<FileKeyRow>> rows = new HashMap<>();

    /** The size of the largest batch of keys asked about. */
    private int biggest;

    /** What runs just after the first lookup, to simulate a row recorded meanwhile. */
    private Runnable hook = () -> {

    };

    /** Whether a lookup was already answered. */
    private boolean looked;

    FakeReferences row(final FileKeyTable table, final String id, final String key) {

        rows.computeIfAbsent(table, name -> new ArrayList<>()).add(new FileKeyRow(table, id, OWNER_PREFIX + id, key));
        return this;
    }

    FakeReferences rowWithoutKey(final FileKeyTable table, final String id) {

        rows.computeIfAbsent(table, name -> new ArrayList<>()).add(new FileKeyRow(table, id, null, null));
        return this;
    }

    FakeReferences afterFirstLookup(final Runnable action) {

        hook = action;
        return this;
    }

    int largestBatch() {

        return biggest;
    }

    @Override
    public Set<String> referenced(final List<FileKeyTable> tables, final Collection<String> keys) {

        biggest = Math.max(biggest, keys.size());
        final Set<String> found = new HashSet<>();

        for (final FileKeyTable table: tables) {

            for (final FileKeyRow row: rows.getOrDefault(table, List.of())) {

                if (row.key() != null && keys.contains(row.key())) {

                    found.add(row.key());
                }
            }
        }

        if (!looked) {

            looked = true;
            hook.run();
        }
        return found;
    }

    @Override
    public boolean recordsNoKey(final List<FileKeyTable> tables) {

        return tables.stream()
            .flatMap(table -> rows.getOrDefault(table, List.of()).stream())
            .noneMatch(row -> row.key() != null);
    }

    @Override
    public void forEachRow(final FileKeyTable table, final Consumer<FileKeyRow> consumer) {

        rows.getOrDefault(table, List.of()).stream().filter(row -> row.key() != null).forEach(consumer);
    }
}
