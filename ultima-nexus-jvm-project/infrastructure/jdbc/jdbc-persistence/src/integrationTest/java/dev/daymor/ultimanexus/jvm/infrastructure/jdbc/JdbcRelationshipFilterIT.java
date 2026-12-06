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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.annotation.Id;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.mapping.AggregateReference;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test of the relationship filter paths of {@link JdbcQueryExecutor} against a live PostgreSQL.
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
@JdbcTest
@Import(JdbcConditionalWriterIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcRelationshipFilterIT {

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

    /** The harbor the leaf does not match. */
    private static final String SOUTH = "south";

    /** The pier in the south harbor. */
    private static final String P_SOUTH = "p-south";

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

    /** The crane-hoist join table. */
    private static final String LINK_TABLE = "rf_crane_hoist";

    /** The crane holding two matching hoists. */
    private static final String BOTH = "both";

    /** The dock with two matching slips. */
    private static final String BUSY = "busy";

    /** The start of an insert. */
    private static final String INSERT_INTO = "INSERT INTO ";

    /** The name of the matching hoists. */
    private static final String STEEL = "steel";

    /** The slip table. */
    private static final String SLIP_TABLE = "rf_slip";

    /** The offset page every list read asks for. */
    private static final FindAllQuery<Object> FIRST_PAGE
        = FindAllQuery.of(new OffsetPageRequest(1L, 50, true), Order.unsorted());

    /** The autowired Spring Data JDBC entry point. */
    @Autowired
    private JdbcAggregateOperations template;

    /** The autowired named-parameter operations. */
    @Autowired
    private NamedParameterJdbcOperations jdbc;

    /** The executor of the piers. */
    private JdbcQueryExecutor<PierRow> piers;

    /** The executor of the cranes. */
    private JdbcQueryExecutor<CraneRow> cranes;

    /** The executor of the docks. */
    private JdbcQueryExecutor<DockRow> docks;

    @BeforeEach
    void setUp() {

        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS rf_harbor (id UUID PRIMARY KEY, name VARCHAR(64))");
        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS rf_pier (id UUID PRIMARY KEY, label VARCHAR(64), harbor_id UUID)");
        jdbc.getJdbcOperations().execute("CREATE TABLE IF NOT EXISTS rf_hoist (id UUID PRIMARY KEY, name VARCHAR(64))");
        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS rf_crane (id UUID PRIMARY KEY, label VARCHAR(64))");
        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS rf_crane_hoist (crane_id UUID NOT NULL, hoist_id UUID NOT NULL, "
                + "PRIMARY KEY (crane_id, hoist_id))");
        jdbc.getJdbcOperations().execute("CREATE TABLE IF NOT EXISTS rf_dock (id UUID PRIMARY KEY, label VARCHAR(64))");
        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS rf_slip (id UUID PRIMARY KEY, name VARCHAR(64), dock_id UUID)");
        Stream.of(LINK_TABLE, "rf_pier", CRANE_TABLE, SLIP_TABLE, DOCK_TABLE, HARBOR_TABLE, HOIST_TABLE)
            .forEach(table -> jdbc.getJdbcOperations().execute("DELETE FROM " + table));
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
        final UUID south = insert(HARBOR_TABLE, SOUTH);
        pier(P_NORTH, north);
        pier(P_SOUTH, south);
        pier(P_OTHER, null);

        final FilterRequest filter = leaf(HARBOR + '.' + NAME, NORTH);

        assertThat(piers.findAll(filter, page()).content()).extracting(PierRow::label).containsExactly(P_NORTH);
        assertThat(piers.count(filter)).isEqualTo(1L);
    }

    @Test
    void shouldSelectThePiersOfTheHarborTheLeafMatchesWhenTheRowHoldsTheKeyAsAnAggregateReference() {

        final UUID north = insert(HARBOR_TABLE, NORTH);
        final UUID south = insert(HARBOR_TABLE, SOUTH);
        pier(P_NORTH, north);
        pier(P_SOUTH, south);
        final JdbcQueryExecutor<ReferencingPierRow> referencing = executor(ReferencingPierRow.class,
            RelationshipFilters.builder().toOne(HARBOR).build(), related(HARBOR_TABLE));
        final FilterRequest filter = leaf(HARBOR + '.' + NAME, NORTH);

        assertThat(referencing.findAll(filter, page()).content()).extracting(ReferencingPierRow::label)
            .containsExactly(P_NORTH);
        assertThat(referencing.count(filter)).isEqualTo(1L);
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

        assertThat(cranes.findAll(filter, page()).content()).extracting(CraneRow::label)
            .containsExactlyInAnyOrder(BOTH, "one");
        assertThat(cranes.count(filter)).isEqualTo(2L);
    }

    @Test
    void shouldSelectTheDocksWhoseChildrenMatchThroughTheInverseKey() {

        final UUID busy = owner(DOCK_TABLE, BUSY);
        final UUID quiet = owner(DOCK_TABLE, "quiet");
        slip("a", busy);
        slip("a", busy);
        slip("b", quiet);

        final FilterRequest filter = leaf(SLIPS + '.' + NAME, "a");

        assertThat(docks.findAll(filter, page()).content()).extracting(DockRow::label).containsExactly(BUSY);
        assertThat(docks.count(filter)).isEqualTo(1L);
    }

    @Test
    void shouldSelectNoPierWhenNoRelatedRowMatchesUnderAnd() {

        pier(P_NORTH, insert(HARBOR_TABLE, NORTH));

        final FilterRequest filter
            = FilterRequest.of(List.of(FilterCriterion.of(HARBOR + '.' + NAME, Operator.EQ, ABSENT),
                FilterCriterion.of(LABEL, Operator.EQ, P_NORTH)), false);

        assertThat(piers.findAll(filter, page()).content()).isEmpty();
        assertThat(piers.count(filter)).isZero();
    }

    @Test
    void shouldIgnoreTheUnmatchedLeafUnderOr() {

        pier(P_NORTH, insert(HARBOR_TABLE, NORTH));
        pier(P_OTHER, null);

        final FilterRequest filter
            = FilterRequest.of(List.of(FilterCriterion.of(HARBOR + '.' + NAME, Operator.EQ, ABSENT),
                FilterCriterion.of(LABEL, Operator.EQ, P_OTHER)), true);

        assertThat(piers.findAll(filter, page()).content()).extracting(PierRow::label).containsExactly(P_OTHER);
    }

    @Test
    void shouldRefuseLeafMatchingMoreRowsThanTheBound() {

        final JdbcQueryExecutor<PierRow> flooded
            = executor(PierRow.class, RelationshipFilters.builder().toOne(HARBOR).build(),
                (filter, limit) -> Stream.generate(UUID::randomUUID).limit(RelationshipFilters.MAX_ROWS + 1L).toList());

        assertThatThrownBy(() -> flooded.count(leaf(HARBOR + '.' + NAME, NORTH)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(String.valueOf(RelationshipFilters.MAX_ROWS));
    }

    @Test
    void shouldNotReachRelatedRowTheRelatedPortHides() {

        pier("p-secret", insert(HARBOR_TABLE, SECRET));

        assertThat(piers.findAll(leaf(HARBOR + '.' + NAME, SECRET), page()).content()).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private static <E> FindAllQuery<E> page() {

        return (FindAllQuery<E>) FIRST_PAGE;
    }

    private <E> JdbcQueryExecutor<E> executor(
        final Class<E> type, final RelationshipFilters registered, final RelationshipFilters.RelatedRows related) {

        final Map<String, RelationshipFilters.RelatedRows> rows
            = Map.of(HARBOR, related, HOISTS, related, SLIPS, related);
        return new JdbcQueryExecutor<>(template, jdbc, () -> mapped(type), type, Criteria.empty(), registered,
            JdbcRelationshipLookups.of(jdbc, rows));
    }

    private RelationalPersistentEntity<?> mapped(final Class<?> type) {

        return template.getConverter().getMappingContext().getRequiredPersistentEntity(type);
    }

    // Stands for the related entity's own output port: it never offers the hidden row.
    private RelationshipFilters.RelatedRows related(final String table) {

        return (filter, limit) -> jdbc.queryForList(
            "SELECT id FROM " + table + " WHERE name = :value AND name <> :hidden LIMIT :limit",
            Map.of("value", filter.criteria().getFirst().values().getFirst(), "hidden", SECRET, "limit", limit),
            UUID.class);
    }

    private static FilterRequest leaf(final String path, final String value) {

        return FilterRequest.of(FilterCriterion.of(path, Operator.EQ, value));
    }

    private UUID insert(final String table, final String name) {

        final UUID id = UUID.randomUUID();
        jdbc.update(INSERT_INTO + table + " (id, name) VALUES (:id, :name)", Map.of("id", id, NAME, name));
        return id;
    }

    private void pier(final String label, final UUID harbor) {

        final Map<String, Object> values = new HashMap<>();
        values.put("id", UUID.randomUUID());
        values.put(LABEL, label);
        values.put(HARBOR, harbor);
        jdbc.update("INSERT INTO rf_pier (id, label, harbor_id) VALUES (:id, :label, :harbor)", values);
    }

    private UUID owner(final String table, final String label) {

        final UUID id = UUID.randomUUID();
        jdbc.update(INSERT_INTO + table + " (id, label) VALUES (:id, :label)", Map.of("id", id, LABEL, label));
        return id;
    }

    private void link(final UUID crane, final UUID hoist) {

        jdbc.update("INSERT INTO rf_crane_hoist (crane_id, hoist_id) VALUES (:crane, :hoist)",
            Map.of("crane", crane, "hoist", hoist));
    }

    private void slip(final String name, final UUID dock) {

        jdbc.update("INSERT INTO rf_slip (id, name, dock_id) VALUES (:id, :name, :dock)",
            Map.of("id", UUID.randomUUID(), NAME, name, "dock", dock));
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
     * A row of the pier table whose harbor is held as an aggregate reference, the way the generated entities do.
     *
     * @param id     the primary key.
     * @param label  what the pier is called.
     * @param harbor the harbor the pier is in, as a key.
     */
    @Table("rf_pier")
    record ReferencingPierRow(
        @Id UUID id, String label, @Column("harbor_id") AggregateReference<PierRow, UUID> harbor) {}

    /**
     * A row of the crane table.
     *
     * @param id    the primary key.
     * @param label what the crane is called.
     */
    @Table(CRANE_TABLE)
    record CraneRow(@Id UUID id, String label) {}

    /**
     * A row of the dock table.
     *
     * @param id    the primary key.
     * @param label what the dock is called.
     */
    @Table(DOCK_TABLE)
    record DockRow(@Id UUID id, String label) {}
}
