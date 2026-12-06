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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalCriteriaFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving {@link R2dbcConditionalWriter} decides a
 * compare-and-set in the database, against a live Postgres.
 *
 * <p>
 * The concurrent case is the reason the writer exists: several callers race to
 * spend one single-use token, and exactly one of them may get it. A read-then-write
 * lets every caller pass the check before any of them writes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
@SuppressWarnings("PMD.TooManyMethods")
class R2dbcConditionalWriterIT {

    /** How many callers race for the one token. */
    private static final int RACERS = 8;

    /** The note every seeded token starts with. */
    private static final String ISSUED = "issued";

    /** The note a spending write stores. */
    private static final String SPENT_NOTE = "spent";

    /** The note a concurrent editor stores. */
    private static final String EDITED = "edited";

    /** The note a replacement built from a stale version carries. */
    private static final String STALE_NOTE = "stale";

    /** The mapped property the condition reads. */
    private static final String CONSUMED_AT = "consumedAt";

    /** The mapped property holding the note. */
    private static final String NOTE = "note";

    /** The mapped version property. */
    private static final String VERSION = "version";

    /** A name no mapped property has. */
    private static final String NOT_A_PROPERTY = "nothing";

    /** The id column the tests read rows back by. */
    private static final String ID = "id";

    /** The autowired reactive template the writer runs against. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The writer under test for unversioned tokens. */
    private R2dbcConditionalWriter<TokenRow> writer;

    /** The writer under test for versioned tokens. */
    private R2dbcConditionalWriter<VersionedTokenRow> versionedWriter;

    @BeforeEach
    void setUp() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS conditional_token (id UUID PRIMARY KEY, note VARCHAR(64), "
                + "consumed_at TIMESTAMP WITH TIME ZONE, version BIGINT)")
            .then()
            .then(template.getDatabaseClient().sql("DELETE FROM conditional_token").then())
            .block();
        writer = new R2dbcConditionalWriter<>(template, TokenRow.class);
        versionedWriter = new R2dbcConditionalWriter<>(template, VersionedTokenRow.class);
    }

    @Test
    void shouldWriteRowWhenItStillMatches() {

        final TokenRow issued = seed();

        StepVerifier.create(writer.updateIf(spent(issued), unspent()))
            .assertNext(written -> assertThat(written.note()).isEqualTo(SPENT_NOTE))
            .verifyComplete();
        assertThat(stored(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldLeaveRowUntouchedWhenItNoLongerMatches() {

        final TokenRow issued = seed();
        writer.updateIf(spent(issued), unspent()).block();

        StepVerifier.create(writer.updateIf(new TokenRow(issued.id(), "again", now()), unspent())).verifyComplete();
        assertThat(stored(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldCompleteEmptyWhenNoRowHasTheId() {

        final TokenRow absent = new TokenRow(UUID.randomUUID(), SPENT_NOTE, now());

        StepVerifier.create(writer.updateIf(absent, unspent())).verifyComplete();
    }

    @Test
    void shouldLetExactlyOneConcurrentWriterWin() {

        final TokenRow issued = seed();

        final Flux<TokenRow> winners = Flux.range(0, RACERS)
            .flatMap(racer -> writer.updateIf(spent(issued), unspent()).subscribeOn(Schedulers.parallel()));

        StepVerifier.create(winners).expectNextCount(1L).verifyComplete();
    }

    @Test
    void shouldWriteNextVersionWhenVersionMatches() {

        final VersionedTokenRow issued = seedVersioned();

        StepVerifier.create(versionedWriter.updateIf(issued.withNote(SPENT_NOTE), Criteria.empty()))
            .assertNext(written -> assertThat(written.version()).isEqualTo(nextVersionOf(issued)))
            .verifyComplete();
        assertThat(storedVersioned(issued.id()).version()).isEqualTo(nextVersionOf(issued));
    }

    @Test
    void shouldRefuseReplacementBuiltFromStaleVersion() {

        final VersionedTokenRow issued = seedVersioned();
        versionedWriter.updateIf(issued.withNote(SPENT_NOTE), Criteria.empty()).block();

        StepVerifier.create(versionedWriter.updateIf(issued.withNote(STALE_NOTE), Criteria.empty())).verifyComplete();
        assertThat(storedVersioned(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldReportStaleVersionWithinScopeAsConcurrentUpdate() {

        final VersionedTokenRow issued = seedVersioned();
        versionedWriter.updateWithin(issued.withNote(SPENT_NOTE), Criteria.empty()).block();

        StepVerifier.create(versionedWriter.updateWithin(issued.withNote(STALE_NOTE), Criteria.empty()))
            .verifyError(OptimisticLockingFailureException.class);
        assertThat(storedVersioned(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldWriteOverTheStoredVersionWhenTheReplacementCarriesNone() {

        final VersionedTokenRow issued = seedVersioned();
        versionedWriter.updateWithin(issued.withNote(SPENT_NOTE), Criteria.empty()).block();
        final VersionedTokenRow unread = new VersionedTokenRow(issued.id(), STALE_NOTE, null);

        StepVerifier.create(versionedWriter.updateWithin(unread, Criteria.empty()))
            .assertNext(written -> assertThat(written.version()).isEqualTo(nextVersionOf(issued) + 1))
            .verifyComplete();
        assertThat(storedVersioned(issued.id()).note()).isEqualTo(STALE_NOTE);
    }

    @Test
    void shouldCompleteEmptyWhenNoVersionedRowHasTheIdOfReplacementCarryingNoVersion() {

        final VersionedTokenRow absent = new VersionedTokenRow(UUID.randomUUID(), SPENT_NOTE, null);

        StepVerifier.create(versionedWriter.updateWithin(absent, Criteria.empty())).verifyComplete();
    }

    @Test
    void shouldCompleteEmptyWhenVersionedRowLiesOutsideScope() {

        final VersionedTokenRow issued = seedVersioned();

        StepVerifier.create(versionedWriter.updateWithin(issued.withNote(SPENT_NOTE), Criteria.where(NOTE).is("none")))
            .verifyComplete();
        assertThat(storedVersioned(issued.id()).note()).isEqualTo(ISSUED);
    }

    @Test
    void shouldKeepConcurrentChangeToUnnamedColumnWhenWritingByFieldName() {

        final TokenRow issued = seed();
        final TokenRow readEarlier = stored(issued.id());
        template.update(TokenRow.class)
            .matching(Query.query(Criteria.where(ID).is(issued.id())))
            .apply(Update.update(NOTE, EDITED))
            .block();

        // the replacement path writes back the note it read and loses the edit; the field path does not
        StepVerifier
            .create(writer.updateFieldsIf(new TokenRow(issued.id(), readEarlier.note(), now()), Set.of(CONSUMED_AT),
                unspent()))
            .assertNext(written -> assertThat(written.note()).as("the row as stored, edit included").isEqualTo(EDITED))
            .verifyComplete();
        assertThat(stored(issued.id()).note()).as("the concurrent edit survives").isEqualTo(EDITED);
        assertThat(stored(issued.id()).consumedAt()).as("the named column is written").isNotNull();
    }

    @Test
    void shouldLoseConcurrentChangeWhenReplacingTheWholeRow() {

        final TokenRow issued = seed();
        final TokenRow readEarlier = stored(issued.id());
        template.update(TokenRow.class)
            .matching(Query.query(Criteria.where(ID).is(issued.id())))
            .apply(Update.update(NOTE, EDITED))
            .block();

        writer.updateIf(new TokenRow(issued.id(), readEarlier.note(), now()), unspent()).block();

        assertThat(stored(issued.id()).note()).as("the contrast the field write exists for").isEqualTo(ISSUED);
    }

    @Test
    void shouldLeaveRowUntouchedWhenFieldWriteNoLongerMatches() {

        final TokenRow issued = seed();
        writer.updateFieldsIf(spent(issued), Set.of(CONSUMED_AT), unspent()).block();
        final Instant firstSpent = stored(issued.id()).consumedAt();

        StepVerifier
            .create(writer.updateFieldsIf(new TokenRow(issued.id(), STALE_NOTE, now().plusSeconds(1)),
                Set.of(CONSUMED_AT), unspent()))
            .verifyComplete();
        assertThat(stored(issued.id()).consumedAt()).isEqualTo(firstSpent);
    }

    @Test
    void shouldCompleteEmptyWhenNoRowHasTheIdOfFieldWrite() {

        final TokenRow absent = new TokenRow(UUID.randomUUID(), SPENT_NOTE, now());

        StepVerifier.create(writer.updateFieldsIf(absent, Set.of(CONSUMED_AT), unspent())).verifyComplete();
    }

    @Test
    void shouldLetExactlyOneConcurrentFieldWriterWin() {

        final TokenRow issued = seed();

        final Flux<TokenRow> winners = Flux.range(0, RACERS)
            .flatMap(racer -> writer.updateFieldsIf(spent(issued), Set.of(CONSUMED_AT), unspent())
                .subscribeOn(Schedulers.parallel()));

        StepVerifier.create(winners).expectNextCount(1L).verifyComplete();
    }

    @Test
    void shouldAdvanceVersionWhenFieldWriteMatchesVersionedRow() {

        final VersionedTokenRow issued = seedVersioned();

        StepVerifier.create(versionedWriter.updateFieldsIf(issued.withNote(SPENT_NOTE), Set.of(NOTE), Criteria.empty()))
            .assertNext(written -> assertThat(written.version()).isEqualTo(nextVersionOf(issued)))
            .verifyComplete();
        assertThat(storedVersioned(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldRefuseFieldWriteFromStaleVersion() {

        final VersionedTokenRow issued = seedVersioned();
        versionedWriter.updateFieldsIf(issued.withNote(SPENT_NOTE), Set.of(NOTE), Criteria.empty()).block();

        StepVerifier.create(versionedWriter.updateFieldsIf(issued.withNote(STALE_NOTE), Set.of(NOTE), Criteria.empty()))
            .verifyComplete();
        assertThat(storedVersioned(issued.id()).note()).isEqualTo(SPENT_NOTE);
    }

    @Test
    void shouldRejectFieldsThatCannotBeWrittenByName() {

        final TokenRow issued = seed();
        final VersionedTokenRow versioned = seedVersioned();

        StepVerifier.create(writer.updateFieldsIf(issued, Set.of(), unspent()))
            .verifyError(IllegalArgumentException.class);
        StepVerifier.create(writer.updateFieldsIf(issued, Set.of(ID), unspent()))
            .verifyError(IllegalArgumentException.class);
        StepVerifier.create(writer.updateFieldsIf(issued, Set.of(NOT_A_PROPERTY), unspent()))
            .verifyError(IllegalArgumentException.class);
        StepVerifier.create(versionedWriter.updateFieldsIf(versioned, Set.of(VERSION), Criteria.empty()))
            .verifyError(IllegalArgumentException.class);
    }

    private static Criteria unspent() {

        final FilterRequest unspent = FilterRequest.of(FilterCriterion.of(CONSUMED_AT, Operator.IS_NULL));

        return RelationalCriteriaFactory.toCriteria(unspent);
    }

    private static long nextVersionOf(final VersionedTokenRow row) {

        return Objects.requireNonNull(row.version(), "an inserted row carries its version") + 1;
    }

    private static TokenRow spent(final TokenRow issued) {

        return new TokenRow(issued.id(), SPENT_NOTE, now());
    }

    private static Instant now() {

        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private TokenRow seed() {

        return template.insert(new TokenRow(UUID.randomUUID(), ISSUED, null)).blockOptional().orElseThrow();
    }

    private VersionedTokenRow seedVersioned() {

        return template.insert(new VersionedTokenRow(UUID.randomUUID(), ISSUED, null)).blockOptional().orElseThrow();
    }

    private TokenRow stored(final UUID id) {

        return template.selectOne(Query.query(Criteria.where(ID).is(id)), TokenRow.class).blockOptional().orElseThrow();
    }

    private VersionedTokenRow storedVersioned(final UUID id) {

        return template.selectOne(Query.query(Criteria.where(ID).is(id)), VersionedTokenRow.class)
            .blockOptional()
            .orElseThrow();
    }

    /**
     * A single-use token, spent by setting {@code consumedAt}.
     *
     * @param id         the primary key.
     * @param note       what the last write said.
     * @param consumedAt when the token was spent, or {@code null} while unspent.
     */
    @Table("conditional_token")
    private record TokenRow(@Id UUID id, String note, @Column("consumed_at") @Nullable Instant consumedAt) {}

    /**
     * The same token under optimistic locking.
     *
     * @param id      the primary key.
     * @param note    what the last write said.
     * @param version the optimistic-locking version.
     */
    @Table("conditional_token")
    private record VersionedTokenRow(@Id UUID id, String note, @Version @Nullable Long version) {

        VersionedTokenRow withNote(final String replacement) {

            return new VersionedTokenRow(id, replacement, version);
        }
    }
}
