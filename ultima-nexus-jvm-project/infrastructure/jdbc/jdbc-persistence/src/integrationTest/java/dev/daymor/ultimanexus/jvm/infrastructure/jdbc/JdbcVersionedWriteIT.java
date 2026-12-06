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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving a write over a versioned row stores a version of its own, against a live PostgreSQL.
 *
 * <p>
 * A generated adapter builds the replacement from a domain model, which holds no version, so the entity reaches the
 * writer with a {@code null} one. Left that way Spring Data JDBC writes without a version check and every such write
 * stores the same next version, which is two representations sharing one {@code ETag}. The cases below decide the
 * remedy: the writer completes the entity with the version the locked row holds, so each write moves the version on,
 * and a version the caller does name is still an expectation and never overwritten.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@JdbcTest
@Import(JdbcConditionalWriterIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcVersionedWriteIT {

    /** The note every seeded row starts with. */
    private static final String ISSUED = "issued";

    /** The note of the first write. */
    private static final String FIRST = "first";

    /** The note of the second write. */
    private static final String SECOND = "second";

    /** The note of a replacement built from a stale version. */
    private static final String STALE = "stale";

    /** The property holding the note. */
    private static final String NOTE = "note";

    /** The autowired Spring Data JDBC entry point. */
    @Autowired
    private JdbcAggregateOperations template;

    /** The autowired named-parameter operations. */
    @Autowired
    private NamedParameterJdbcOperations jdbc;

    /** The autowired transaction manager each write runs under. */
    @Autowired
    private PlatformTransactionManager transactionManager;

    /** Runs each write in its own transaction. */
    private TransactionTemplate transactions;

    /** The writer under test. */
    private JdbcConditionalWriter<VersionedRow> writer;

    @BeforeEach
    void setUp() {

        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS versioned_write_row (id UUID PRIMARY KEY, note VARCHAR(64), "
                + "version BIGINT)");
        jdbc.getJdbcOperations().execute("DELETE FROM versioned_write_row");
        transactions = new TransactionTemplate(transactionManager);
        writer = new JdbcConditionalWriter<>(template, jdbc, VersionedRow.class);
    }

    @Test
    void shouldGiveEveryReplacementCarryingNoVersionItsOwnNextVersion() {

        final VersionedRow issued = seed();

        final Optional<VersionedRow> first = replace(unversioned(issued, FIRST));
        final Optional<VersionedRow> second = replace(unversioned(issued, SECOND));

        assertThat(first).map(VersionedRow::version).contains(nextVersionOf(issued));
        assertThat(second).map(VersionedRow::version).contains(nextVersionOf(issued) + 1);
        assertThat(stored(issued.id())).extracting(VersionedRow::note, VersionedRow::version)
            .containsExactly(SECOND, nextVersionOf(issued) + 1);
    }

    @Test
    void shouldGiveEveryFieldWriteCarryingNoVersionItsOwnNextVersion() {

        final VersionedRow issued = seed();

        final Optional<VersionedRow> written = transactions
            .execute(status -> writer.updateFieldsIf(unversioned(issued, FIRST), Set.of(NOTE), FilterRequest.empty()));

        assertThat(written).map(VersionedRow::version).contains(nextVersionOf(issued));
    }

    @Test
    void shouldGiveEveryUnconditionalReplacementItsOwnNextVersion() {

        final VersionedRow issued = seed();

        final Optional<VersionedRow> first = transactions.execute(status -> writer.replace(unversioned(issued, FIRST)));
        final Optional<VersionedRow> second
            = transactions.execute(status -> writer.replace(unversioned(issued, SECOND)));

        assertThat(first).map(VersionedRow::version).contains(nextVersionOf(issued));
        assertThat(second).map(VersionedRow::version).contains(nextVersionOf(issued) + 1);
    }

    @Test
    void shouldCarryTheStoredVersionOntoEntityThatHasNone() {

        final VersionedRow issued = seed();

        final VersionedRow carried = writer.withStoredVersion(unversioned(issued, FIRST));

        assertThat(carried).extracting(VersionedRow::note, VersionedRow::version)
            .containsExactly(FIRST, issued.version());
    }

    @Test
    void shouldKeepTheVersionAnEntityAlreadyNames() {

        final VersionedRow issued = seed();
        replace(issued.withNote(FIRST));

        final VersionedRow carried = writer.withStoredVersion(issued.withNote(STALE));

        assertThat(carried.version()).as("a version the caller names is an expectation, not a gap to fill")
            .isEqualTo(issued.version());
    }

    @Test
    void shouldRefuseReplacementNamingStaleVersionEvenAfterOneCarryingNoneWasWritten() {

        final VersionedRow issued = seed();
        replace(unversioned(issued, FIRST));

        final Optional<VersionedRow> stale = replace(issued.withNote(STALE));

        assertThat(stale).isEmpty();
        assertThat(stored(issued.id()).note()).isEqualTo(FIRST);
    }

    @Test
    void shouldLeaveEntityAloneWhenNoRowIsStored() {

        final VersionedRow absent = new VersionedRow(UUID.randomUUID(), ISSUED, null);

        assertThat(writer.withStoredVersion(absent)).isEqualTo(absent);
    }

    @Test
    void shouldLeaveEntityAloneWhenItHasNoVersionProperty() {

        final PlainRow plain = new PlainRow(UUID.randomUUID(), ISSUED);
        final JdbcConditionalWriter<PlainRow> plainWriter = new JdbcConditionalWriter<>(template, jdbc, PlainRow.class);

        assertThat(plainWriter.withStoredVersion(plain)).isEqualTo(plain);
    }

    private Optional<VersionedRow> replace(final VersionedRow replacement) {

        return Objects
            .requireNonNull(transactions.execute(status -> writer.updateIf(replacement, FilterRequest.empty())));
    }

    private VersionedRow seed() {

        return template.insert(new VersionedRow(UUID.randomUUID(), ISSUED, null));
    }

    private VersionedRow stored(final UUID id) {

        return Objects.requireNonNull(template.findById(id, VersionedRow.class), "the seeded row is stored");
    }

    private static VersionedRow unversioned(final VersionedRow row, final String note) {

        return new VersionedRow(row.id(), note, null);
    }

    private static long nextVersionOf(final VersionedRow row) {

        return Objects.requireNonNull(row.version(), "an inserted row carries its version") + 1;
    }

    /**
     * A row under optimistic locking.
     *
     * @param id      the primary key.
     * @param note    what the last write said.
     * @param version the optimistic-locking version.
     */
    @Table("versioned_write_row")
    record VersionedRow(@Id UUID id, String note, @Version @Nullable Long version) {

        VersionedRow withNote(final String replacement) {

            return new VersionedRow(id, replacement, version);
        }
    }

    /**
     * A row with no version property.
     *
     * @param id   the primary key.
     * @param note what the last write said.
     */
    @Table("versioned_write_row")
    record PlainRow(@Id UUID id, String note) {}
}
