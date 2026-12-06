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
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.data.annotation.Id;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test of the relationship filter paths of {@link R2dbcQueryExecutor} against a live PostgreSQL.
 *
 * <p>
 * The cases decide what a filter that reaches through a relationship promises: a to-one, a join table and an inverse
 * key each select the owners whose related rows satisfy the leaf, an owner with several matching related rows is
 * returned once, a leaf nothing matches selects no owner under AND and is ignored under OR, a leaf matching more rows
 * than the bound is refused, and a related row the related port hides cannot be reached through the owner.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
class R2dbcRelationshipFilterIT {

    /** The leaf column of the related rows. */
    private static final String NAME = "name";

    /** The to-one relationship of a pier. */
    private static final String HARBOR = "harbor";

    /** The collection relationship of a crane. */
    private static final String HOISTS = "hoists";

    /** The inverse relationship of a dock. */
    private static final String SLIPS = "slips";

    /** The label column of every owner. */
    private static final String LABEL = "label";

    /** The related row a related port hides. */
    private static final String SECRET = "secret";

    /** The related row most cases look for. */
    private static final String NORTH = "north";

    /** The pier in the north harbor. */
    private static final String P_NORTH = "p-north";

    /** The pier in no harbor. */
    private static final String P_OTHER = "p-other";

    /** A related name no row carries. */
    private static final String ABSENT = "absent";

    /** The harbor table. */
    private static final String HARBOR_TABLE = "rf_harbor";

    /** The hoist table. */
    private static final String HOIST_TABLE = "rf_hoist";

    /** The crane table. */
    private static final String CRANE_TABLE = "rf_crane";

    /** The dock table. */
    private static final String DOCK_TABLE = "rf_dock";

    /** The slip table. */
    private static final String SLIP_TABLE = "rf_slip";

    /** The crane-hoist join table. */
    private static final String LINK_TABLE = "rf_crane_hoist";

    /** The name of the matching hoists. */
    private static final String STEEL = "steel";

    /** The crane holding two matching hoists. */
    private static final String BOTH = "both";

    /** The dock with two matching slips. */
    private static final String BUSY = "busy";

    /** The page size of every list read. */
    private static final int PAGE_SIZE = 50;

    /** The start of an insert. */
    private static final String INSERT_INTO = "INSERT INTO ";

    /** The autowired reactive template the executors run against. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The executor of the piers. */
    private R2dbcQueryExecutor<PierRow> piers;

    /** The executor of the cranes. */
    private R2dbcQueryExecutor<CraneRow> cranes;

    /** The executor of the docks. */
    private R2dbcQueryExecutor<DockRow> docks;

    @BeforeEach
    void setUp() {

        Stream
            .of("CREATE TABLE IF NOT EXISTS rf_harbor (id UUID PRIMARY KEY, name VARCHAR(64))",
                "CREATE TABLE IF NOT EXISTS rf_pier (id UUID PRIMARY KEY, label VARCHAR(64), harbor_id UUID)",
                "CREATE TABLE IF NOT EXISTS rf_hoist (id UUID PRIMARY KEY, name VARCHAR(64))",
                "CREATE TABLE IF NOT EXISTS rf_crane (id UUID PRIMARY KEY, label VARCHAR(64))",
                "CREATE TABLE IF NOT EXISTS rf_crane_hoist (crane_id UUID NOT NULL, hoist_id UUID NOT NULL, "
                    + "PRIMARY KEY (crane_id, hoist_id))",
                "CREATE TABLE IF NOT EXISTS rf_dock (id UUID PRIMARY KEY, label VARCHAR(64))",
                "CREATE TABLE IF NOT EXISTS rf_slip (id UUID PRIMARY KEY, name VARCHAR(64), dock_id UUID)",
                "DELETE FROM rf_crane_hoist", "DELETE FROM rf_pier", "DELETE FROM rf_crane", "DELETE FROM rf_slip",
                "DELETE FROM rf_dock", "DELETE FROM rf_harbor", "DELETE FROM rf_hoist")
            .forEach(sql -> template.getDatabaseClient().sql(sql).then().block());
        piers = executor(PierRow.class, RelationshipFilters.builder().toOne(HARBOR).build(), related(HARBOR_TABLE));
        cranes = executor(CraneRow.class,
            RelationshipFilters.builder()
                .joinTable(HOISTS, new RelationshipFilters.Link(LINK_TABLE, "crane_id", "hoist_id"))
                .build(),
            related(HOIST_TABLE));
        docks = executor(DockRow.class, RelationshipFilters.builder().inverseKey(SLIPS, SLIP_TABLE, "dock_id").build(),
            related(SLIP_TABLE));
    }

    @Test
    void shouldSelectThePiersOfTheHarborTheLeafMatches() {

        final UUID north = insert(HARBOR_TABLE, NORTH);
        final UUID south = insert(HARBOR_TABLE, "south");
        pier(P_NORTH, north);
        pier("p-south", south);
        pier(P_OTHER, null);

        final FilterRequest filter = leaf(HARBOR + '.' + NAME, NORTH);

        StepVerifier.create(piers.findAll(filter, page()).map(PierRow::label)).expectNext(P_NORTH).verifyComplete();
        StepVerifier.create(piers.count(filter)).expectNext(1L).verifyComplete();
    }

    @Test
    void shouldReturnOneCraneOnceWhenSeveralOfItsHoistsMatch() {

        final UUID steel = insert(HOIST_TABLE, STEEL);
        final UUID alloy = insert(HOIST_TABLE, STEEL);
        final UUID wood = insert(HOIST_TABLE, "wood");
        final UUID both = owner(CRANE_TABLE, BOTH);
        final UUID one = owner(CRANE_TABLE, "one");
        owner(CRANE_TABLE, "none");
        link(both, steel);
        link(both, alloy);
        link(one, wood);
        link(one, steel);

        final FilterRequest filter = leaf(HOISTS + '.' + NAME, STEEL);

        StepVerifier.create(cranes.findAll(filter, page()).map(CraneRow::label).collectList())
            .assertNext(labels -> assertThat(labels).containsExactlyInAnyOrder(BOTH, "one"))
            .verifyComplete();
        StepVerifier.create(cranes.count(filter)).expectNext(2L).verifyComplete();
    }

    @Test
    void shouldSelectTheDocksWhoseChildrenMatchThroughTheInverseKey() {

        final UUID busy = owner(DOCK_TABLE, BUSY);
        final UUID quiet = owner(DOCK_TABLE, "quiet");
        slip("a", busy);
        slip("a", busy);
        slip("b", quiet);

        final FilterRequest filter = leaf(SLIPS + '.' + NAME, "a");

        StepVerifier.create(docks.findAll(filter, page()).map(DockRow::label)).expectNext(BUSY).verifyComplete();
        StepVerifier.create(docks.count(filter)).expectNext(1L).verifyComplete();
    }

    @Test
    void shouldSelectNoPierWhenNoRelatedRowMatchesUnderAnd() {

        pier(P_NORTH, insert(HARBOR_TABLE, NORTH));

        final FilterRequest filter
            = FilterRequest.of(List.of(FilterCriterion.of(HARBOR + '.' + NAME, Operator.EQ, ABSENT),
                FilterCriterion.of(LABEL, Operator.EQ, P_NORTH)), false);

        StepVerifier.create(piers.findAll(filter, page())).verifyComplete();
        StepVerifier.create(piers.count(filter)).expectNext(0L).verifyComplete();
    }

    @Test
    void shouldIgnoreTheUnmatchedLeafUnderOr() {

        pier(P_NORTH, insert(HARBOR_TABLE, NORTH));
        pier(P_OTHER, null);

        final FilterRequest filter
            = FilterRequest.of(List.of(FilterCriterion.of(HARBOR + '.' + NAME, Operator.EQ, ABSENT),
                FilterCriterion.of(LABEL, Operator.EQ, P_OTHER)), true);

        StepVerifier.create(piers.findAll(filter, page()).map(PierRow::label)).expectNext(P_OTHER).verifyComplete();
    }

    @Test
    void shouldRefuseLeafMatchingMoreRowsThanTheBound() {

        final R2dbcQueryExecutor<PierRow> flooded
            = executor(PierRow.class, RelationshipFilters.builder().toOne(HARBOR).build(), (filter, limit) -> Mono
                .just(Stream.generate(UUID::randomUUID).limit(RelationshipFilters.MAX_ROWS + 1L).toList()));

        StepVerifier.create(flooded.count(leaf(HARBOR + '.' + NAME, NORTH)))
            .expectErrorSatisfies(error -> assertThat(error).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining(String.valueOf(RelationshipFilters.MAX_ROWS)))
            .verify();
    }

    @Test
    void shouldNotReachRelatedRowTheRelatedPortHides() {

        pier("p-secret", insert(HARBOR_TABLE, SECRET));

        StepVerifier.create(piers.findAll(leaf(HARBOR + '.' + NAME, SECRET), page())).verifyComplete();
    }

    private static <E> FindAllQuery<E> page() {

        return FindAllQuery.of(new OffsetPageRequest(1L, PAGE_SIZE, true), Order.unsorted());
    }

    private <E> R2dbcQueryExecutor<E> executor(
        final Class<E> type, final RelationshipFilters registered, final R2dbcRelationships.RelatedRows related) {

        final Map<String, R2dbcRelationships.RelatedRows> rows
            = Map.of(HARBOR, related, HOISTS, related, SLIPS, related);
        return new R2dbcQueryExecutor<>(template, type, Criteria.empty(), R2dbcRelationships.of(registered, rows));
    }

    // Stands for the related entity's own output port: it never offers the hidden row.
    private R2dbcRelationships.RelatedRows related(final String table) {

        return (filter, limit) -> template.getDatabaseClient()
            .sql("SELECT id FROM " + table + " WHERE name = :value AND name <> :hidden LIMIT " + limit)
            .bind("value", filter.criteria().getFirst().values().getFirst())
            .bind("hidden", SECRET)
            .map((row, metadata) -> (Object) row.get(0, UUID.class))
            .all()
            .collectList()
            .map(ids -> (List<?>) ids);
    }

    private static FilterRequest leaf(final String path, final String value) {

        return FilterRequest.of(FilterCriterion.of(path, Operator.EQ, value));
    }

    private UUID insert(final String table, final String name) {

        final UUID id = UUID.randomUUID();
        template.getDatabaseClient()
            .sql(INSERT_INTO + table + " (id, name) VALUES (:id, :name)")
            .bind("id", id)
            .bind(NAME, name)
            .then()
            .block();
        return id;
    }

    private void pier(final String label, final UUID harbor) {

        final DatabaseClient.GenericExecuteSpec statement = template.getDatabaseClient()
            .sql("INSERT INTO rf_pier (id, label, harbor_id) VALUES (:id, :label, :harbor)")
            .bind("id", UUID.randomUUID())
            .bind(LABEL, label);

        if (harbor == null) {

            statement.bindNull(HARBOR, UUID.class).then().block();
        } else {

            statement.bind(HARBOR, harbor).then().block();
        }
    }

    private UUID owner(final String table, final String label) {

        final UUID id = UUID.randomUUID();
        template.getDatabaseClient()
            .sql(INSERT_INTO + table + " (id, label) VALUES (:id, :label)")
            .bind("id", id)
            .bind(LABEL, label)
            .then()
            .block();
        return id;
    }

    private void link(final UUID crane, final UUID hoist) {

        template.getDatabaseClient()
            .sql("INSERT INTO rf_crane_hoist (crane_id, hoist_id) VALUES (:crane, :hoist)")
            .bind("crane", crane)
            .bind("hoist", hoist)
            .then()
            .block();
    }

    private void slip(final String name, final UUID dock) {

        template.getDatabaseClient()
            .sql("INSERT INTO rf_slip (id, name, dock_id) VALUES (:id, :name, :dock)")
            .bind("id", UUID.randomUUID())
            .bind(NAME, name)
            .bind("dock", dock)
            .then()
            .block();
    }

    /**
     * A row of the pier table.
     *
     * @param id       the primary key.
     * @param label    what the pier is called.
     * @param harborId the harbor the pier is in.
     */
    @Table("rf_pier")
    record PierRow(@Id UUID id, String label, @Column("harbor_id") UUID harborId) {}

    /**
     * A row of the crane table.
     *
     * @param id    the primary key.
     * @param label what the crane is called.
     */
    @Table("rf_crane")
    record CraneRow(@Id UUID id, String label) {}

    /**
     * A row of the dock table.
     *
     * @param id    the primary key.
     * @param label what the dock is called.
     */
    @Table("rf_dock")
    record DockRow(@Id UUID id, String label) {}
}
