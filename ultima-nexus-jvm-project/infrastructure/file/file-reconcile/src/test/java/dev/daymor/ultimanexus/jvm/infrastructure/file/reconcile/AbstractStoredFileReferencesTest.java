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
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The behaviour every reader of the file tables must have, run against each reader and a real (in-memory) database.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
abstract class AbstractStoredFileReferencesTest {

    /** The column of every test table holding the storage key. */
    protected static final String KEY_COLUMN = "storage_key";

    /** A key the owned table records. */
    private static final String IN_OWNED = "in-owned";

    /** A key the ledger records. */
    private static final String IN_LEDGER = "in-ledger";

    /** The key of the batch the owned table records. */
    private static final String BATCH_HIT = "batch-7";

    /** What the keys of the paged rows start with. */
    private static final String ROW_PREFIX = "row-";

    /** A table with an owner column and uuid identities. */
    protected static final FileKeyTable OWNED = new FileKeyTable("owned_file", "id", "owner_id", KEY_COLUMN);

    /** A table without an owner column and with text identities. */
    protected static final FileKeyTable LEDGER = new FileKeyTable("ledger_blob", "content_hash", null, KEY_COLUMN);

    /** More rows than one page holds. */
    private static final int ROWS = FileKeySql.PAGE_SIZE * 2 + 3;

    /** A key that would match every row if a value ever reached the SQL text. */
    private static final String INJECTION = "x' OR '1'='1";

    /**
     * Creates the reader under test over a fresh database holding {@link #OWNED} and {@link #LEDGER}.
     *
     * @return the reader.
     */
    abstract StoredFileReferences reader();

    /**
     * Inserts a row of {@link #OWNED}.
     *
     * @param id    the row's identity.
     * @param owner the owner's identity.
     * @param key   the storage key, or {@code null}.
     */
    abstract void insertOwned(UUID id, UUID owner, String key);

    /**
     * Inserts a row of {@link #LEDGER}.
     *
     * @param hash the content hash.
     * @param key  the storage key.
     */
    abstract void insertLedger(String hash, String key);

    @Test
    void findsTheKeysAnyTableRecordsAndNothingElse() {

        final StoredFileReferences reader = reader();

        insertOwned(UUID.randomUUID(), UUID.randomUUID(), IN_OWNED);
        insertLedger("h1", IN_LEDGER);
        insertOwned(UUID.randomUUID(), UUID.randomUUID(), "unrelated");

        final Set<String> found
            = reader.referenced(List.of(OWNED, LEDGER), List.of(IN_OWNED, IN_LEDGER, "in-neither", IN_OWNED));

        assertThat(found).containsExactlyInAnyOrder(IN_OWNED, IN_LEDGER);
        assertThat(reader.referenced(List.of(OWNED), List.of())).isEmpty();
    }

    @Test
    void aValueNeverReachesTheSqlText() {

        final StoredFileReferences reader = reader();

        insertOwned(UUID.randomUUID(), UUID.randomUUID(), "x");

        assertThat(reader.referenced(List.of(OWNED), List.of(INJECTION))).isEmpty();
    }

    @Test
    void answersBatchesAsLargeAsTheReconcilerAsks() {

        final StoredFileReferences reader = reader();
        final List<String> keys = new ArrayList<>();

        for (int i = 0; i < FileReconciler.BATCH_SIZE; i++) {

            keys.add("batch-" + i);
        }
        insertOwned(UUID.randomUUID(), UUID.randomUUID(), BATCH_HIT);

        assertThat(reader.referenced(List.of(OWNED), keys)).containsExactly(BATCH_HIT);
    }

    @Test
    void tellsWhetherAnyTableRecordsKeys() {

        final StoredFileReferences reader = reader();

        assertThat(reader.recordsNoKey(List.of(OWNED, LEDGER))).isTrue();

        insertOwned(UUID.randomUUID(), UUID.randomUUID(), null);
        assertThat(reader.recordsNoKey(List.of(OWNED, LEDGER))).isTrue();

        insertLedger("h1", "k");
        assertThat(reader.recordsNoKey(List.of(OWNED, LEDGER))).isFalse();
        assertThat(reader.recordsNoKey(List.of(OWNED))).isTrue();
    }

    @Test
    void readsEveryRowWithKeysPageByPageInIdOrder() {

        final StoredFileReferences reader = reader();
        final List<UUID> ids = new ArrayList<>();

        for (int i = 0; i < ROWS; i++) {

            final UUID id = UUID.randomUUID();

            ids.add(id);
            insertOwned(id, UUID.nameUUIDFromBytes(id.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                ROW_PREFIX + id);
        }
        insertOwned(UUID.randomUUID(), UUID.randomUUID(), null);
        final List<FileKeyRow> rows = new ArrayList<>();

        reader.forEachRow(OWNED, rows::add);

        assertThat(rows).hasSize(ROWS);
        assertThat(rows).extracting(FileKeyRow::id)
            .containsExactlyInAnyOrderElementsOf(ids.stream().map(UUID::toString).toList());
        assertThat(rows).extracting(FileKeyRow::id).isSorted();
        assertThat(rows).allSatisfy(row -> {

            assertThat(row.key()).isEqualTo(ROW_PREFIX + row.id());
            assertThat(row.ownerId()).isNotNull();
            assertThat(row.table()).isEqualTo(OWNED);
        });
    }

    @Test
    void aTableWithoutOwnerColumnReadsWithoutOwner() {

        final StoredFileReferences reader = reader();

        insertLedger("h1", "k1");
        insertLedger("h2", "k2");
        final List<FileKeyRow> rows = new ArrayList<>();

        reader.forEachRow(LEDGER, rows::add);

        assertThat(rows).extracting(FileKeyRow::id).containsExactly("h1", "h2");
        assertThat(rows).extracting(FileKeyRow::ownerId).containsOnlyNulls();
        assertThat(rows).extracting(FileKeyRow::key).containsExactly("k1", "k2");
    }
}
