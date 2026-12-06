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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MigrationLock}: recorded versions are kept, a new table and a batch of new constraints
 * take the next free versions, and the lock renders back to the file it was read from.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationLockTest {

    /** A table the committed lock records first. */
    private static final String TRACK = "track";

    /** A table the committed lock records second. */
    private static final String ALBUM = "album";

    /** A table the committed lock does not know. */
    private static final String PLAYLIST = "playlist";

    /** A constraint the committed lock does not know. */
    private static final String NEW_CONSTRAINT = "fk_playlist_track_id";

    /** The version the committed lock gave its foreign keys. */
    private static final int LOCKED_KEYS = 3;

    /** The first version the committed lock leaves free. */
    private static final int FIRST_FREE = 4;

    /** The start of the line creating the track table. */
    private static final String CREATE_TRACK = "001 create_track ";

    /** The start of the line creating the album table. */
    private static final String CREATE_ALBUM = "002 create_album ";

    /** The id column's clause. */
    private static final String ID = "id uuid not null";

    /** The primary key's clause. */
    private static final String PRIMARY_KEY = "PRIMARY KEY (id)";

    /** A column added after the table's creation. */
    private static final String RATING = "rating integer";

    /** The name of a lock file. */
    private static final String SCHEMA_LOCK = "schema.lock";

    /** The clauses of a table holding nothing but its id. */
    private static final String ID_CLAUSES = "id uuid not null, PRIMARY KEY (id)";

    /** The name of the foreign key the committed lock records. */
    private static final String TRACK_ALBUM_KEY_NAME = "fk_track_album_id";

    /** The foreign key the committed lock records. */
    private static final String TRACK_ALBUM_KEY
        = TRACK_ALBUM_KEY_NAME + " FOREIGN KEY (album_id) REFERENCES album (id) ON DELETE CASCADE";

    /** The foreign key the tests add. */
    private static final String NEW_KEY = NEW_CONSTRAINT + " FOREIGN KEY (track_id) REFERENCES track (id)";

    /** The committed lock the tests start from. */
    private static final List<String> COMMITTED = List.of("# committed", CREATE_TRACK + ID_CLAUSES,
        CREATE_ALBUM + ID_CLAUSES, "003 add_foreign_keys " + TRACK_ALBUM_KEY);

    @Test
    void shouldKeepRecordedVersionAndGiveNewTableNextFreeOne() {

        final MigrationLock lock = MigrationLock.parse(COMMITTED);

        final List<Integer> versions
            = List.of(lock.versionOfTable(ALBUM), lock.versionOfTable(PLAYLIST), lock.versionOfTable(TRACK));

        assertThat(versions).containsExactly(2, FIRST_FREE, 1);
    }

    @Test
    void shouldGiveEveryNewConstraintOneSharedVersionAfterTheTables() {

        final MigrationLock lock = MigrationLock.parse(COMMITTED);
        lock.versionOfTable(PLAYLIST);

        final List<Integer> versions = List.of(lock.versionOfConstraint(TRACK_ALBUM_KEY_NAME, TRACK_ALBUM_KEY),
            lock.versionOfConstraint("fk_playlist_owner_id", "fk_playlist_owner_id FOREIGN KEY (owner_id)"),
            lock.versionOfConstraint(NEW_CONSTRAINT, NEW_KEY));

        assertThat(versions).containsExactly(LOCKED_KEYS, FIRST_FREE + 1, FIRST_FREE + 1);
    }

    @Test
    void shouldRenderRecordedAndNewScriptsInVersionOrder() {

        final MigrationLock lock = MigrationLock.parse(COMMITTED);
        lock.versionOfTable(PLAYLIST);
        lock.versionOfConstraint(NEW_CONSTRAINT, NEW_KEY);

        assertThat(lock.render()).endsWith(CREATE_TRACK
            + ID_CLAUSES
            + "\n002 create_album "
            + ID_CLAUSES
            + "\n003 add_foreign_keys "
            + TRACK_ALBUM_KEY
            + "\n004 create_playlist\n005 add_foreign_keys "
            + NEW_KEY
            + "\n");
    }

    @Test
    void shouldReadTheClausesOfRecordedTable() {

        final MigrationLock lock = MigrationLock.parse(COMMITTED);

        assertThat(lock.creation(TRACK)).containsExactly(ID, PRIMARY_KEY);
    }

    @Test
    void shouldFindRecordedForeignKeyByItsNameAndNothingElse() {

        final MigrationLock lock = MigrationLock.parse(COMMITTED);

        assertThat(lock.constraintDefinition(TRACK_ALBUM_KEY_NAME)).isEqualTo(TRACK_ALBUM_KEY);
        assertThat(lock.constraintDefinition(NEW_CONSTRAINT)).isNull();
    }

    @Test
    void shouldListEveryTableWithRecordedScript() {

        final MigrationLock lock = MigrationLock
            .parse(List.of(COMMITTED.get(1), COMMITTED.get(2), COMMITTED.get(3), "004 alter_playlist rating integer"));

        assertThat(lock.tables()).containsExactly(TRACK, ALBUM, PLAYLIST);
    }

    @Test
    void shouldRefuseVersionGivenTwiceNamingBothLinesAndTheFile(@TempDir final Path directory) throws IOException {

        final Path file = Files.write(directory.resolve(SCHEMA_LOCK),
            List.of(CREATE_TRACK + ID_CLAUSES, CREATE_ALBUM + ID_CLAUSES, "002 create_playlist " + ID_CLAUSES));

        assertThatThrownBy(() -> MigrationLock.from(Map.of(MigrationLock.OPTION, file.toString())))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("schema.lock line 3 repeats version 002, which line 2 already holds");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "001 create_track", "create_track id uuid not null", "abc create_track id uuid", "001 rename_track id uuid",
        "001 create_ id uuid", "99999999999 create_track id uuid", "001", "003 add_foreign_keys"
    })
    void shouldRefuseMalformedLineNamingTheFileAndTheLine(final String line) {

        final List<String> lines = List.of("# header", "", "001 create_album " + ID_CLAUSES, line);

        assertThatThrownBy(() -> MigrationLock.parse(lines)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("migrations.lock line 4 is not '<version> <description> <clauses>'")
            .hasMessageContaining(line)
            .hasMessageContaining("updateMigrationLock");
    }

    @Test
    void shouldReadShapeWhoseClausesHoldCommasInsideParenthesesAndQuotes() {

        final String shape = "id uuid not null, price numeric(19, 2), CHECK (code <> 'a, b'), PRIMARY KEY (id)";
        final MigrationLock lock = MigrationLock.parse(List.of(CREATE_TRACK + shape));

        assertThat(lock.creation(TRACK)).containsExactly(ID, "price numeric(19, 2)", "CHECK (code <> 'a, b')",
            PRIMARY_KEY);
        assertThat(lock.render()).endsWith(CREATE_TRACK + shape + "\n");
    }

    @Test
    void shouldRecordTableShapeAndAlterationAtNextFreeVersion() {

        final MigrationLock lock = MigrationLock.parse(COMMITTED);
        lock.recordCreation(TRACK, List.of(ID, PRIMARY_KEY));

        final int alteration = lock.record("alter_" + TRACK, List.of(RATING));

        assertThat(alteration).isEqualTo(FIRST_FREE);
        assertThat(lock.alterationsOf(TRACK)).containsExactly(Map.entry(FIRST_FREE, List.of(RATING)));
        assertThat(lock.render()).contains(CREATE_TRACK + ID_CLAUSES + "\n")
            .endsWith("004 alter_track rating integer\n");
    }

    @Test
    void shouldNameTheLockFileItWasReadFrom(@TempDir final Path directory) throws IOException {

        final Path file = Files.write(directory.resolve(SCHEMA_LOCK), COMMITTED);

        final MigrationLock lock = MigrationLock.from(Map.of(MigrationLock.OPTION, file.toString()));

        assertThat(lock.fileName()).isEqualTo(SCHEMA_LOCK);
    }

    @Test
    void shouldReadTheNamedFileAndStayInactiveWithoutOne(@TempDir final Path directory) throws IOException {

        final Path file = Files.write(directory.resolve("migrations.lock"), COMMITTED);

        final MigrationLock named = MigrationLock.from(Map.of(MigrationLock.OPTION, file.toString()));
        final MigrationLock unnamed = MigrationLock.from(Map.of());

        assertThat(List.of(named.active(), named.versionOfTable(ALBUM), unnamed.active())).containsExactly(true, 2,
            false);
    }

    @Test
    void shouldStartFromOneWhenNamedFileDoesNotExistYet(@TempDir final Path directory) {

        final MigrationLock lock
            = MigrationLock.from(Map.of(MigrationLock.OPTION, directory.resolve("absent.lock").toString()));

        assertThat(lock.versionOfTable(TRACK)).isEqualTo(1);
    }
}
