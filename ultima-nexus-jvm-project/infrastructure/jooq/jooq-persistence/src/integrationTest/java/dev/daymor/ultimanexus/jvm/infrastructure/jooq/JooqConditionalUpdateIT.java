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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SQLDialect;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving the compare-and-set statement a generated jOOQ
 * output adapter emits decides the race in the database, against a live
 * PostgreSQL.
 *
 * <p>
 * The adapter writes a single {@code UPDATE … WHERE id = ? AND <condition>},
 * the condition translated by {@link JooqConditionFactory} and, for an owned
 * entity, narrowed by {@link JooqOwnedRows}; the affected-row count is the
 * answer. Each write here is that exact statement in its own transaction. The
 * concurrent case is the reason it exists: several callers race to spend one
 * single-use token on separate threads, and exactly one of them may get it —
 * the database serialises the updates on the row, and re-evaluates the losers'
 * condition against the row the winner left.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqConditionalUpdateIT {

    /** How many callers race for the one token. */
    private static final int RACERS = 8;

    /** The table every test writes. */
    private static final String TABLE_NAME = "conditional_token";

    /** The note every seeded token starts with. */
    private static final String ISSUED = "issued";

    /** The note a spending write stores. */
    private static final String SPENT = "spent";

    /** The subject owning every seeded token. */
    private static final String ALICE = "alice";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The jOOQ context over the live container. */
    private static DSLContext dsl;

    /** The token table as the live database describes it. */
    private static Table<?> tokens;

    /** The primary-key column. */
    private static Field<UUID> id;

    /** The note column. */
    private static Field<String> note;

    /** The owner column. */
    private static Field<String> owner;

    /** The spent-at column. */
    private static Field<OffsetDateTime> consumedAt;

    @BeforeAll
    static void startDatabase() {

        POSTGRES.start();
        final PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        dsl = DSL.using(dataSource, SQLDialect.POSTGRES);
        dsl.execute("CREATE TABLE "
            + TABLE_NAME
            + " (id UUID PRIMARY KEY, note VARCHAR(64), owner VARCHAR(64), "
            + "consumed_at TIMESTAMP WITH TIME ZONE)");
        tokens = dsl.meta().getTables(TABLE_NAME).getFirst();
        id = tokens.field("id", UUID.class);
        note = tokens.field("note", String.class);
        owner = tokens.field("owner", String.class);
        consumedAt = tokens.field("consumed_at", OffsetDateTime.class);
    }

    @AfterAll
    static void stopDatabase() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        dsl.deleteFrom(tokens).execute();
    }

    @Test
    void shouldWriteRowWhenItStillMatches() {

        final UUID token = seed();

        final boolean written = spend(token, DSL.noCondition());

        assertThat(written).isTrue();
        assertThat(storedNote(token)).isEqualTo(SPENT);
    }

    @Test
    void shouldLeaveRowUntouchedWhenItNoLongerMatches() {

        final UUID token = seed();
        spend(token, DSL.noCondition());

        final boolean written = dsl.transactionResult(transaction -> DSL.using(transaction)
            .update(tokens)
            .set(note, "again")
            .where(id.eq(token).and(JooqConditionFactory.toCondition(tokens, unspent())))
            .execute()
            == 1);

        assertThat(written).isFalse();
        assertThat(storedNote(token)).isEqualTo(SPENT);
    }

    @Test
    void shouldWriteNothingWhenNoRowHasTheId() {

        final boolean written = spend(UUID.randomUUID(), DSL.noCondition());

        assertThat(written).isFalse();
    }

    @Test
    void shouldLeaveRowUntouchedWhenItLiesOutsideScope() {

        final UUID token = seed();

        final boolean written = spend(token, JooqOwnedRows.scoped(owner, OwnershipScope.ownedOnly("bob")));

        assertThat(written).isFalse();
        assertThat(storedNote(token)).isEqualTo(ISSUED);
    }

    @Test
    void shouldWriteRowWhenItLiesWithinScope() {

        final UUID token = seed();

        final boolean written = spend(token, JooqOwnedRows.scoped(owner, OwnershipScope.ownedOnly(ALICE)));

        assertThat(written).isTrue();
        assertThat(storedNote(token)).isEqualTo(SPENT);
    }

    @Test
    void shouldLetExactlyOneConcurrentWriterWin() throws InterruptedException, ExecutionException {

        final UUID token = seed();
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<Boolean>> racers = new ArrayList<>(RACERS);

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> {

                start.await();
                return spend(token, DSL.noCondition());
            });
        }

        assertThat(winners(racers)).isEqualTo(1);
        assertThat(storedNote(token)).isEqualTo(SPENT);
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

    @Test
    void shouldEraseOnlyTheOwnersRows() {

        seed();
        seed();
        dsl.insertInto(tokens).set(id, UUID.randomUUID()).set(note, ISSUED).set(owner, "bob").execute();

        final long erased = JooqOwnedRows.erase(dsl, tokens, owner, ALICE);

        assertThat(erased).isEqualTo(2);
        assertThat(dsl.fetchCount(tokens)).isEqualTo(1);
    }

    private static boolean spend(final UUID token, final Condition scope) {

        return dsl.transactionResult(transaction -> DSL.using(transaction)
            .update(tokens)
            .set(note, SPENT)
            .set(consumedAt, OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS))
            .where(id.eq(token).and(JooqConditionFactory.toCondition(tokens, unspent())).and(scope))
            .execute()
            == 1);
    }

    private static FilterRequest unspent() {

        return FilterRequest.of(FilterCriterion.of("consumedAt", Operator.IS_NULL));
    }

    private static UUID seed() {

        final UUID token = UUID.randomUUID();
        dsl.insertInto(tokens).set(id, token).set(note, ISSUED).set(owner, ALICE).execute();
        return token;
    }

    private static String storedNote(final UUID token) {

        final Record row = dsl.select(note).from(tokens).where(id.eq(token)).fetchSingle();
        return row.get(note);
    }
}
