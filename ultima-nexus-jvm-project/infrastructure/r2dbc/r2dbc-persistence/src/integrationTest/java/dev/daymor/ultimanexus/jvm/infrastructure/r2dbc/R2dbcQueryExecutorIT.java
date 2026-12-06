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

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.data.annotation.Id;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalCriteriaFactory;

/**
 * Integration test proving {@link R2dbcQueryExecutor} and
 * {@link RelationalCriteriaFactory} execute real reactive SQL against a live
 * Postgres database through the R2DBC layer slice.
 *
 * <p>
 * {@link DataR2dbcTest} loads only the R2DBC layer; a
 * {@link PostgreSQLContainer} wired as a {@link ServiceConnection} supplies
 * the connection factory so the autowired {@link R2dbcEntityTemplate} runs
 * against the real database. The test seeds a handful of rows, then asserts
 * the executor's reactive {@code count} and filtered {@code findAll} emit
 * the expected results through a {@link StepVerifier} — verifying the
 * framework-neutral filter and page query translate to working SQL, not
 * just to a renderable {@code Criteria}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
class R2dbcQueryExecutorIT {

    /** The searched word. */
    private static final String TERM = "rocket";

    /** A note title mentioning the term once. */
    private static final String ENGINE = "rocket engine";

    /** A note title mentioning the term three times, the best match. */
    private static final String TRIPLE = "rocket rocket rocket launch";

    /** The page size of the note queries. */
    private static final int PAGE_SIZE = 10;

    /** The seeded row count. */
    private static final int SEEDED = 3;

    /** The filter field exercised across the reactive read assertions. */
    private static final String REFERENCE = "reference";

    /** The autowired reactive template the executor runs against. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The executor under test, bound to the seeded table. */
    private R2dbcQueryExecutor<AccountRow> executor;

    @BeforeEach
    void setUp() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS account (id UUID PRIMARY KEY, reference VARCHAR(64))")
            .then()
            .then(template.getDatabaseClient().sql("DELETE FROM account").then())
            .block();
        seed("REF-1");
        seed("REF-2");
        seed("OTHER");
        executor = new R2dbcQueryExecutor<>(template, AccountRow.class);
    }

    @Test
    void shouldCountEverySeededRowReactivelyWhenNoFilter() {

        StepVerifier.create(executor.count()).expectNext((long) SEEDED).verifyComplete();
    }

    @Test
    void shouldCountOnlyMatchingRowsReactivelyWhenFiltered() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.STARTS_WITH, "REF"));

        StepVerifier.create(executor.count(filter)).expectNext(2L).verifyComplete();
    }

    @Test
    void shouldStreamOnlyMatchingRowsReactivelyWhenFilteredFindAll() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.STARTS_WITH, "REF"));
        final FindAllQuery<AccountRow> query = FindAllQuery.of(new OffsetPageRequest(1, 10, false), Order.unsorted());

        StepVerifier.create(executor.findAll(filter, query)).expectNextCount(2L).verifyComplete();
    }

    @Test
    void shouldStreamOnlyRowsMatchingTheTermWhenFullTextFiltered() {

        seedNotes();
        final NoteExecutor notes = new NoteExecutor(template);
        final FilterRequest filter = search(TERM);

        StepVerifier.create(notes.executor()
            .findAll(filter, notes.query(Order.unsorted()))
            .map(NoteRow::title)
            .collectList()
            .map(titles -> titles.stream().sorted().toList())).expectNext(List.of(ENGINE, TRIPLE)).verifyComplete();
    }

    @Test
    void shouldCountOnlyRowsMatchingTheTermWhenFullTextFiltered() {

        seedNotes();
        final FilterRequest filter = search(TERM);

        StepVerifier.create(new NoteExecutor(template).executor().count(filter)).expectNext(2L).verifyComplete();
    }

    @Test
    void shouldEmitNothingWhenNoRowMatchesTheTerm() {

        seedNotes();
        final NoteExecutor notes = new NoteExecutor(template);
        final FilterRequest filter = search("submarine");

        StepVerifier.create(notes.executor().findAll(filter, notes.query(Order.unsorted()))).verifyComplete();
    }

    @Test
    void shouldRankTheBestMatchFirstAcrossPagesWhenSortedBySearchRank() {

        seedNotes();
        final NoteExecutor notes = new NoteExecutor(template);
        final FilterRequest filter = search(TERM);
        final FindAllQuery<NoteRow> firstOnly
            = FindAllQuery.of(new OffsetPageRequest(1, 1, false), Order.<NoteRow>by(Sort.desc("_searchRank")));

        StepVerifier.create(notes.executor().findAll(filter, firstOnly).map(NoteRow::title))
            .expectNext(TRIPLE)
            .verifyComplete();
    }

    private static FilterRequest search(final String term) {

        return FilterRequest.of(FilterCriterion.of("searchVector", Operator.MATCHES, term));
    }

    private void seedNotes() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS note (id UUID PRIMARY KEY, title VARCHAR(128), search_vector tsvector"
                + " GENERATED ALWAYS AS (to_tsvector('english', coalesce(title, ''))) STORED)")
            .then()
            .then(template.getDatabaseClient().sql("DELETE FROM note").then())
            .block();
        template.insert(new NoteRow(UUID.randomUUID(), ENGINE)).block();
        template.insert(new NoteRow(UUID.randomUUID(), "garden hose")).block();
        template.insert(new NoteRow(UUID.randomUUID(), TRIPLE)).block();
    }

    private void seed(final String reference) {

        template.insert(new AccountRow(UUID.randomUUID(), reference)).block();
    }

    /**
     * A minimal R2DBC-mapped row mirroring the shape the framework's
     * reactive entity generator emits.
     *
     * @param id        the primary key.
     * @param reference the indexed reference column.
     */
    @Table("account")
    private record AccountRow(@Id UUID id, @Column("reference") String reference) {}

    /**
     * A row whose generated {@code search_vector} column the full-text tests search.
     *
     * @param id    the primary key.
     * @param title the searched text.
     */
    @Table("note")
    private record NoteRow(@Id UUID id, @Column("title") String title) {}

    /**
     * The executor over the note table.
     *
     * @param executor the executor under test.
     */
    private record NoteExecutor(R2dbcQueryExecutor<NoteRow> executor) {

        NoteExecutor(final R2dbcEntityTemplate template) {

            this(new R2dbcQueryExecutor<>(template, NoteRow.class));
        }

        FindAllQuery<NoteRow> query(final Order<NoteRow> order) {

            return FindAllQuery.of(new OffsetPageRequest(1, PAGE_SIZE, false), order);
        }
    }
}
