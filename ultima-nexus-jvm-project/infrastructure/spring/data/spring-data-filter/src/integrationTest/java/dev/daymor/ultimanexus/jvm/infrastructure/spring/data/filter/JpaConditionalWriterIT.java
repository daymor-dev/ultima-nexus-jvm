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

import java.time.Instant;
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

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;

import org.hibernate.cfg.JdbcSettings;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.data.jpa.domain.Specification;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test proving {@link JpaConditionalWriter} decides a
 * compare-and-set in the database, against a live PostgreSQL.
 *
 * <p>
 * Every write runs in its own resource-local transaction, as a service call
 * would: the locking read holds the row until that transaction commits. The
 * concurrent case is the reason the writer exists — several callers race to
 * spend one single-use token on separate threads, and exactly one of them may
 * get it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaConditionalWriterIT {

    /** How many callers race for the one token. */
    private static final int RACERS = 8;

    /** The property the spending write names. */
    private static final String CONSUMED_AT_FIELD = "consumedAt";

    /** The names of the property the spending write names. */
    private static final Set<String> CONSUMED_AT = Set.of(CONSUMED_AT_FIELD);

    /** The note a concurrent editor stores. */
    private static final String EDITED = "edited";

    /** The note of a replacement built from a stale version. */
    private static final String STALE_NOTE = "stale";

    /** The note a write racing a spent token stores. */
    private static final String AGAIN = "again";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The persistence unit over the live container. */
    private static EntityManagerFactory entityManagerFactory;

    /** The tokens the tests write. */
    private static ConditionalTokenStore store;

    @BeforeAll
    static void startDatabase() {

        POSTGRES.start();
        final PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        entityManagerFactory = new PersistenceConfiguration("conditional-write").managedClass(ConditionalToken.class)
            .managedClass(VersionedConditionalToken.class)
            .property(JdbcSettings.JAKARTA_NON_JTA_DATASOURCE, dataSource)
            .property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "drop-and-create")
            .createEntityManagerFactory();
        store = new ConditionalTokenStore(entityManagerFactory);
    }

    @AfterAll
    static void stopDatabase() {

        entityManagerFactory.close();
        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        store.clear();
    }

    @Test
    void shouldWriteRowWhenItStillMatches() {

        final ConditionalToken issued = store.seed();

        final Optional<ConditionalToken> written = store.spend(issued.getId());

        assertThat(written).map(ConditionalToken::getNote).contains(ConditionalTokenStore.SPENT_NOTE);
        assertThat(store.stored(issued.getId()).getConsumedAt()).isNotNull();
    }

    @Test
    void shouldLeaveRowUntouchedWhenItNoLongerMatches() {

        final ConditionalToken issued = store.seed();
        store.spend(issued.getId());

        final Optional<ConditionalToken> again
            = entityManagerFactory.callInTransaction(entityManager -> JpaConditionalWriter.updateIf(entityManager,
                ConditionalToken.class, issued.getId(), ConditionalTokenStore.unspent(),
                new ConditionalToken(issued.getId(), AGAIN, ConditionalTokenStore.now()), locked -> entityManager
                    .merge(new ConditionalToken(issued.getId(), AGAIN, ConditionalTokenStore.now()))));

        assertThat(again).isEmpty();
        assertThat(store.stored(issued.getId()).getNote()).isEqualTo(ConditionalTokenStore.SPENT_NOTE);
    }

    @Test
    void shouldReturnEmptyWhenNoRowHasTheId() {

        final Optional<ConditionalToken> written = store.spend(UUID.randomUUID());

        assertThat(written).isEmpty();
    }

    @Test
    void shouldLeaveRowUntouchedWhenAddressingSpecificationExcludesIt() {

        final ConditionalToken issued = store.seed();
        final Specification<ConditionalToken> othersRow = (root, query, builder) -> builder
            .and(builder.equal(root.get("id"), issued.getId()), builder.equal(root.get("note"), "someone else's"));

        final Optional<ConditionalToken> written = entityManagerFactory
            .callInTransaction(entityManager -> JpaConditionalWriter.updateIf(entityManager, ConditionalToken.class,
                othersRow, ConditionalTokenStore.unspent(), ConditionalTokenStore.spent(issued.getId()),
                locked -> entityManager.merge(ConditionalTokenStore.spent(issued.getId()))));

        assertThat(written).isEmpty();
        assertThat(store.stored(issued.getId()).getNote()).isEqualTo(ConditionalTokenStore.ISSUED);
    }

    @Test
    void shouldLetExactlyOneConcurrentWriterWin() throws InterruptedException, ExecutionException {

        final ConditionalToken issued = store.seed();
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<Boolean>> racers = new ArrayList<>(RACERS);

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> {

                start.await();
                return store.spend(issued.getId()).isPresent();
            });
        }

        assertThat(winners(racers)).isEqualTo(1);
        assertThat(store.stored(issued.getId()).getNote()).isEqualTo(ConditionalTokenStore.SPENT_NOTE);
    }

    @Test
    void shouldAdvanceVersionOnceWhenVersionMatches() {

        final VersionedConditionalToken issued = store.seedVersioned();

        final Optional<VersionedConditionalToken> written
            = store.replaceVersioned(issued, ConditionalTokenStore.SPENT_NOTE);

        assertThat(written).map(VersionedConditionalToken::getVersion).contains(nextVersionOf(issued));
        assertThat(store.storedVersioned(issued.getId()).getVersion()).isEqualTo(nextVersionOf(issued));
    }

    @Test
    void shouldAdvanceVersionWhenReplacementChangesNothing() {

        final VersionedConditionalToken issued = store.seedVersioned();

        final Optional<VersionedConditionalToken> written
            = store.replaceVersioned(issued, ConditionalTokenStore.ISSUED);

        assertThat(written).isPresent();
        assertThat(store.storedVersioned(issued.getId()).getVersion()).isEqualTo(nextVersionOf(issued));
    }

    @Test
    void shouldRefuseReplacementBuiltFromStaleVersion() {

        final VersionedConditionalToken issued = store.seedVersioned();
        store.replaceVersioned(issued, ConditionalTokenStore.SPENT_NOTE);

        final Optional<VersionedConditionalToken> stale = store.replaceVersioned(issued, STALE_NOTE);

        assertThat(stale).isEmpty();
        assertThat(store.storedVersioned(issued.getId()).getNote()).isEqualTo(ConditionalTokenStore.SPENT_NOTE);
    }

    @Test
    void shouldKeepConcurrentChangeToUnnamedColumnWhenWritingByFieldName() {

        final ConditionalToken issued = store.seed();
        final ConditionalToken readEarlier = store.stored(issued.getId());
        store.editNote(issued.getId(), EDITED);

        final Optional<ConditionalToken> written = store.spendFields(
            new ConditionalToken(issued.getId(), readEarlier.getNote(), ConditionalTokenStore.now()), CONSUMED_AT);

        assertThat(written).map(ConditionalToken::getNote).as("the row as stored, edit included").contains(EDITED);
        assertThat(store.stored(issued.getId()).getNote()).as("the concurrent edit survives").isEqualTo(EDITED);
        assertThat(store.stored(issued.getId()).getConsumedAt()).as("the named column is written").isNotNull();
    }

    @Test
    void shouldLeaveRowUntouchedWhenFieldWriteNoLongerMatches() {

        final ConditionalToken issued = store.seed();
        store.spendFields(ConditionalTokenStore.spent(issued.getId()), CONSUMED_AT);
        final Instant firstSpent = store.stored(issued.getId()).getConsumedAt();

        final Optional<ConditionalToken> again = store.spendFields(
            new ConditionalToken(issued.getId(), AGAIN, ConditionalTokenStore.now().plusSeconds(1)), CONSUMED_AT);

        assertThat(again).isEmpty();
        assertThat(store.stored(issued.getId()).getConsumedAt()).isEqualTo(firstSpent);
    }

    @Test
    void shouldReturnEmptyWhenNoRowHasTheIdOfFieldWrite() {

        assertThat(store.spendFields(ConditionalTokenStore.spent(UUID.randomUUID()), CONSUMED_AT)).isEmpty();
    }

    @Test
    void shouldLetExactlyOneConcurrentFieldWriterWin() throws InterruptedException, ExecutionException {

        final ConditionalToken issued = store.seed();
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<Boolean>> racers = new ArrayList<>(RACERS);

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> {

                start.await();
                return store.spendFields(ConditionalTokenStore.spent(issued.getId()), CONSUMED_AT).isPresent();
            });
        }

        assertThat(winners(racers)).isEqualTo(1);
    }

    @Test
    void shouldAdvanceVersionAndRefuseStaleVersionWhenWritingFieldsOfVersionedRow() {

        final VersionedConditionalToken issued = store.seedVersioned();

        final Optional<VersionedConditionalToken> written
            = store.writeVersionedFields(issued, ConditionalTokenStore.SPENT_NOTE);
        final Optional<VersionedConditionalToken> stale = store.writeVersionedFields(issued, STALE_NOTE);

        assertThat(written).map(VersionedConditionalToken::getVersion).contains(nextVersionOf(issued));
        assertThat(stale).isEmpty();
        assertThat(store.storedVersioned(issued.getId()).getNote()).isEqualTo(ConditionalTokenStore.SPENT_NOTE);
    }

    @Test
    void shouldRejectFieldsThatCannotBeWrittenByName() {

        final ConditionalToken issued = store.seed();
        final Set<String> none = Set.of();
        final Set<String> identifier = Set.of("id");
        final Set<String> unknown = Set.of("nothing");

        assertThatThrownBy(() -> store.spendFields(issued, none)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> store.spendFields(issued, identifier)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> store.spendFields(issued, unknown)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectVersionAsFieldOfVersionedRow() {

        final VersionedConditionalToken issued = store.seedVersioned();
        final Set<String> version = Set.of("version");

        assertThatThrownBy(() -> store.writeFields(issued, version)).isInstanceOf(IllegalArgumentException.class);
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

    private static long nextVersionOf(final VersionedConditionalToken token) {

        return Objects.requireNonNull(token.getVersion(), "a persisted token carries its version") + 1;
    }
}
