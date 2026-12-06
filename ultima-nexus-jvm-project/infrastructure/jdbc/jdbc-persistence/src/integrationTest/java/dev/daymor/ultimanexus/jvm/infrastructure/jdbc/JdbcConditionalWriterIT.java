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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.repository.config.AbstractJdbcConfiguration;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test proving {@link JdbcConditionalWriter} decides a
 * compare-and-set in the database, against a live PostgreSQL.
 *
 * <p>
 * The test itself runs outside any transaction, and every write runs in its
 * own, as a service call would: the locking read holds the row until that
 * transaction commits. The concurrent case is the reason the writer exists —
 * several callers race to spend one single-use token on separate threads, and
 * exactly one of them may get it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@JdbcTest
@SuppressWarnings("PMD.TooManyMethods")
@Import(JdbcConditionalWriterIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcConditionalWriterIT {

    /** How many callers race for the one token. */
    private static final int RACERS = 8;

    /** The note every seeded token starts with. */
    private static final String ISSUED = "issued";

    /** The note a spending write stores. */
    private static final String SPENT_NOTE = "spent";

    /** The subject owning every seeded token. */
    private static final String ALICE = "alice";

    /** Why a seeded token is always found. */
    private static final String SEEDED = "the seeded token is stored";

    /** The mapped property holding a token's owner. */
    private static final String OWNER = "owner";

    /** The note of a write that lost the race. */
    private static final String AGAIN = "again";

    /** The note of a replacement built from a stale version. */
    private static final String STALE_NOTE = "stale";

    /** The statement a concurrent editor changes the note with. */
    private static final String EDIT_NOTE = "UPDATE conditional_token SET note = ? WHERE id = ?";

    /** The note a concurrent editor stores. */
    private static final String EDITED = "edited";

    /** The property the spending write names. */
    private static final String CONSUMED_AT = "consumedAt";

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

    /** The writer under test for unversioned tokens. */
    private JdbcConditionalWriter<TokenRow> writer;

    /** The owner-scoped access the scoped writes run against. */
    private JdbcOwnedRows<TokenRow> ownedRows;

    /** The writer under test for versioned tokens. */
    private JdbcConditionalWriter<VersionedTokenRow> versionedWriter;

    @BeforeEach
    void setUp() {

        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS conditional_token (id UUID PRIMARY KEY, note VARCHAR(64), "
                + "owner VARCHAR(64), consumed_at TIMESTAMP WITH TIME ZONE)");
        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS conditional_versioned_token (id UUID PRIMARY KEY, "
                + "note VARCHAR(64), version BIGINT)");
        jdbc.getJdbcOperations().execute("DELETE FROM conditional_token");
        jdbc.getJdbcOperations().execute("DELETE FROM conditional_versioned_token");
        transactions = new TransactionTemplate(transactionManager);
        writer = new JdbcConditionalWriter<>(template, jdbc, TokenRow.class);
        ownedRows = new JdbcOwnedRows<>(template, jdbc, TokenRow.class, OWNER, "");
        versionedWriter = new JdbcConditionalWriter<>(template, jdbc, VersionedTokenRow.class);
    }

    @Test
    void shouldWriteRowWhenItStillMatches() {

        final TokenRow issued = seed();

        final Optional<TokenRow> written = spend(issued.id());

        assertThat(written).map(TokenRow::note).contains(SPENT_NOTE);
        assertThat(stored(issued.id()).consumedAt()).isNotNull();
    }

    @Test
    void shouldLeaveRowUntouchedWhenItNoLongerMatches() {

        final TokenRow issued = seed();
        spend(issued.id());

        final Optional<TokenRow> again = transactions
            .execute(status -> writer.updateIf(new TokenRow(issued.id(), AGAIN, ALICE, now()), unspent()));

        assertThat(again).isEmpty();
        assertThat(stored(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldReturnEmptyWhenNoRowHasTheId() {

        final Optional<TokenRow> written = spend(UUID.randomUUID());

        assertThat(written).isEmpty();
    }

    @Test
    void shouldWriteRowWhenItLiesWithinScope() {

        final TokenRow issued = seed();

        final Optional<TokenRow> written = transactions.execute(
            status -> writer.updateIf(spent(issued.id()), unspent(), OwnershipScope.ownedOnly(ALICE), ownedRows));

        assertThat(written).isPresent();
        assertThat(stored(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldLeaveRowUntouchedWhenItLiesOutsideScope() {

        final TokenRow issued = seed();

        final Optional<TokenRow> written = transactions.execute(
            status -> writer.updateIf(spent(issued.id()), unspent(), OwnershipScope.ownedOnly("bob"), ownedRows));

        assertThat(written).isEmpty();
        assertThat(stored(issued.id()).note()).isEqualTo(ISSUED);
    }

    @Test
    void shouldLetExactlyOneConcurrentWriterWin() throws InterruptedException, ExecutionException {

        final TokenRow issued = seed();
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<Boolean>> racers = new ArrayList<>(RACERS);

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> {

                start.await();
                return spend(issued.id()).isPresent();
            });
        }

        assertThat(winners(racers)).isEqualTo(1);
        assertThat(stored(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldWriteNextVersionWhenVersionMatches() {

        final VersionedTokenRow issued = seedVersioned();

        final Optional<VersionedTokenRow> written = replaceVersioned(issued.withNote(SPENT_NOTE));

        assertThat(written).map(VersionedTokenRow::version).contains(nextVersionOf(issued));
        assertThat(storedVersioned(issued.id()).version()).isEqualTo(nextVersionOf(issued));
    }

    @Test
    void shouldRefuseReplacementBuiltFromStaleVersion() {

        final VersionedTokenRow issued = seedVersioned();
        replaceVersioned(issued.withNote(SPENT_NOTE));

        final Optional<VersionedTokenRow> stale = replaceVersioned(issued.withNote(STALE_NOTE));

        assertThat(stale).isEmpty();
        assertThat(storedVersioned(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldKeepConcurrentChangeToUnnamedColumnWhenWritingByFieldName() {

        final TokenRow issued = seed();
        final TokenRow readEarlier = stored(issued.id());
        jdbc.getJdbcOperations().update(EDIT_NOTE, EDITED, issued.id());

        final Optional<TokenRow> written = spendFields(new TokenRow(issued.id(), readEarlier.note(), ALICE, now()));

        assertThat(written).map(TokenRow::note).as("the row as stored, edit included").contains(EDITED);
        assertThat(stored(issued.id()).note()).as("the concurrent edit survives").isEqualTo(EDITED);
        assertThat(stored(issued.id()).consumedAt()).as("the named column is written").isNotNull();
    }

    @Test
    void shouldLoseConcurrentChangeWhenReplacingTheWholeRow() {

        final TokenRow issued = seed();
        final TokenRow readEarlier = stored(issued.id());
        jdbc.getJdbcOperations().update(EDIT_NOTE, EDITED, issued.id());

        transactions
            .execute(status -> writer.updateIf(new TokenRow(issued.id(), readEarlier.note(), ALICE, now()), unspent()));

        assertThat(stored(issued.id()).note()).as("the contrast the field write exists for").isEqualTo(ISSUED);
    }

    @Test
    void shouldLeaveRowUntouchedWhenFieldWriteNoLongerMatches() {

        final TokenRow issued = seed();
        spendFields(spent(issued.id()));
        final Instant firstSpent = stored(issued.id()).consumedAt();

        final Optional<TokenRow> again = spendFields(new TokenRow(issued.id(), AGAIN, ALICE, now().plusSeconds(1)));

        assertThat(again).isEmpty();
        assertThat(stored(issued.id()).consumedAt()).isEqualTo(firstSpent);
    }

    @Test
    void shouldReturnEmptyWhenNoRowHasTheIdOfFieldWrite() {

        assertThat(spendFields(spent(UUID.randomUUID()))).isEmpty();
    }

    @Test
    void shouldWriteFieldsOnlyWithinScope() {

        final TokenRow issued = seed();

        final Optional<TokenRow> foreign = transactions.execute(status -> writer.updateFieldsIf(spent(issued.id()),
            Set.of(CONSUMED_AT), unspent(), OwnershipScope.ownedOnly("bob"), ownedRows));
        final Optional<TokenRow> own = transactions.execute(status -> writer.updateFieldsIf(spent(issued.id()),
            Set.of(CONSUMED_AT), unspent(), OwnershipScope.ownedOnly(ALICE), ownedRows));

        assertThat(foreign).isEmpty();
        assertThat(own).isPresent();
    }

    @Test
    void shouldLetExactlyOneConcurrentFieldWriterWin() throws InterruptedException, ExecutionException {

        final TokenRow issued = seed();
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<Boolean>> racers = new ArrayList<>(RACERS);

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> {

                start.await();
                return spendFields(spent(issued.id())).isPresent();
            });
        }

        assertThat(winners(racers)).isEqualTo(1);
    }

    @Test
    void shouldAdvanceVersionAndRefuseStaleVersionWhenWritingFieldsOfVersionedRow() {

        final VersionedTokenRow issued = seedVersioned();

        final Optional<VersionedTokenRow> written = transactions.execute(
            status -> versionedWriter.updateFieldsIf(issued.withNote(SPENT_NOTE), Set.of(NOTE), FilterRequest.empty()));
        final Optional<VersionedTokenRow> stale = transactions.execute(
            status -> versionedWriter.updateFieldsIf(issued.withNote(STALE_NOTE), Set.of(NOTE), FilterRequest.empty()));

        assertThat(written).map(VersionedTokenRow::version).contains(nextVersionOf(issued));
        assertThat(stale).isEmpty();
        assertThat(storedVersioned(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldRejectFieldsThatCannotBeWrittenByName() {

        final TokenRow issued = seed();

        assertThatThrownBy(() -> spendFields(issued, Set.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> spendFields(issued, Set.of("id"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> spendFields(issued, Set.of("nothing"))).isInstanceOf(IllegalArgumentException.class);
    }

    private Optional<TokenRow> spendFields(final TokenRow replacement) {

        return spendFields(replacement, Set.of(CONSUMED_AT));
    }

    private Optional<TokenRow> spendFields(final TokenRow replacement, final Set<String> fields) {

        return Objects
            .requireNonNull(transactions.execute(status -> writer.updateFieldsIf(replacement, fields, unspent())));
    }

    private static int winners(final List<Callable<Boolean>> racers) throws InterruptedException, ExecutionException {

        int won = 0;

        try (ExecutorService executor = Executors.newFixedThreadPool(RACERS)) {

            for (final Future<Boolean> outcome: executor.invokeAll(racers)) {

                if (outcome.get()) {

                    won++;
                }
            }
        }
        return won;
    }

    private Optional<TokenRow> spend(final UUID id) {

        return Objects.requireNonNull(transactions.execute(status -> writer.updateIf(spent(id), unspent())));
    }

    private Optional<VersionedTokenRow> replaceVersioned(final VersionedTokenRow replacement) {

        return Objects.requireNonNull(
            transactions.execute(status -> versionedWriter.updateIf(replacement, FilterRequest.empty())));
    }

    private static FilterRequest unspent() {

        return FilterRequest.of(FilterCriterion.of(CONSUMED_AT, Operator.IS_NULL));
    }

    private static TokenRow spent(final UUID id) {

        return new TokenRow(id, SPENT_NOTE, ALICE, now());
    }

    private static Instant now() {

        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static long nextVersionOf(final VersionedTokenRow row) {

        return Objects.requireNonNull(row.version(), "an inserted row carries its version") + 1;
    }

    private TokenRow seed() {

        return template.insert(new TokenRow(UUID.randomUUID(), ISSUED, ALICE, null));
    }

    private VersionedTokenRow seedVersioned() {

        return template.insert(new VersionedTokenRow(UUID.randomUUID(), ISSUED, null));
    }

    private TokenRow stored(final UUID id) {

        return Objects.requireNonNull(template.findById(id, TokenRow.class), SEEDED);
    }

    private VersionedTokenRow storedVersioned(final UUID id) {

        return Objects.requireNonNull(template.findById(id, VersionedTokenRow.class), SEEDED);
    }

    /**
     * A single-use token, spent by setting {@code consumedAt}.
     *
     * @param id         the primary key.
     * @param note       what the last write said.
     * @param owner      the subject the token belongs to.
     * @param consumedAt when the token was spent, or {@code null} while unspent.
     */
    @Table("conditional_token")
    record TokenRow(@Id UUID id, String note, String owner, @Column("consumed_at") @Nullable Instant consumedAt) {}

    /**
     * The token under optimistic locking.
     *
     * @param id      the primary key.
     * @param note    what the last write said.
     * @param version the optimistic-locking version.
     */
    @Table("conditional_versioned_token")
    record VersionedTokenRow(@Id UUID id, String note, @Version @Nullable Long version) {

        VersionedTokenRow withNote(final String replacement) {

            return new VersionedTokenRow(id, replacement, version);
        }
    }

    /**
     * Provides the Spring Data JDBC mapping and template over a PostgreSQL
     * container the slice connects to through {@link ServiceConnection}.
     */
    @SpringBootConfiguration(proxyBeanMethods = false)
    static class ContainerConfig extends AbstractJdbcConfiguration {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {

            return new PostgreSQLContainer("postgres:18-alpine");
        }
    }
}
