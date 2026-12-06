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

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.jooq.DSLContext;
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
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test of the relationship filter paths of {@link JooqQueryExecutor} against a live PostgreSQL.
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
class JooqRelationshipFilterIT {

    /** The harbor table. */
    private static final String HARBOR_TABLE = "rf_harbor";

    /** The hoist table. */
    private static final String HOIST_TABLE = "rf_hoist";

    /** The join column of a crane. */
    private static final String CRANE_COLUMN = "crane_id";

    /** The join column of a hoist. */
    private static final String HOIST_COLUMN = "hoist_id";

    /** The key column of a slip. */
    private static final String DOCK_COLUMN = "dock_id";

    /** The pier in the north harbor. */
    private static final String P_NORTH = "p-north";

    /** The crane holding two matching hoists. */
    private static final String BOTH = "both";

    /** The dock with two matching slips. */
    private static final String BUSY = "busy";

    /** A related name no row carries. */
    private static final String ABSENT = "absent";

    /** The pier in no harbor. */
    private static final String P_OTHER = "p-other";

    /** The pier table. */
    private static final String PIER_TABLE = "rf_pier";

    /** The crane table. */
    private static final String CRANE_TABLE = "rf_crane";

    /** The dock table. */
    private static final String DOCK_TABLE = "rf_dock";

    /** The crane-hoist join table. */
    private static final String LINK_TABLE = "rf_crane_hoist";

    /** The slip table. */
    private static final String SLIP_TABLE = "rf_slip";

    /** The related port's name column and the filter path of a to-one leaf. */
    private static final String NAME = "name";

    /** The to-one relationship of a pier. */
    private static final String HARBOR = "harbor";

    /** The collection relationship of a crane. */
    private static final String HOISTS = "hoists";

    /** The inverse relationship of a dock. */
    private static final String SLIPS = "slips";

    /** The label every owner row carries. */
    private static final String LABEL = "label";

    /** The related row a related port hides. */
    private static final String SECRET = "secret";

    /** The related row every case looks for. */
    private static final String NORTH = "north";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The offset page every list read asks for. */
    private static final FindAllQuery<OwnerRow> FIRST_PAGE
        = FindAllQuery.of(new OffsetPageRequest(1L, 50, true), Order.unsorted());

    /** The offset page every pier read asks for. */
    private static final FindAllQuery<PierRow> PIER_PAGE
        = FindAllQuery.of(new OffsetPageRequest(1L, 50, true), Order.unsorted());

    /** The jOOQ context over the live container. */
    private static DSLContext dsl;

    /** The pier table. */
    private static Table<?> piers;

    /** The crane table. */
    private static Table<?> cranes;

    /** The dock table. */
    private static Table<?> docks;

    /** The executor of the piers. */
    private JooqQueryExecutor<PierRow> pierExecutor;

    /** The executor of the cranes. */
    private JooqQueryExecutor<OwnerRow> craneExecutor;

    /** The executor of the docks. */
    private JooqQueryExecutor<OwnerRow> dockExecutor;

    @BeforeAll
    static void startDatabase() {

        POSTGRES.start();
        final PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        dsl = DSL.using(dataSource, SQLDialect.POSTGRES);
        dsl.execute("CREATE TABLE rf_harbor (id UUID PRIMARY KEY, name VARCHAR(64) NOT NULL)");
        dsl.execute("CREATE TABLE rf_pier (id UUID PRIMARY KEY, label VARCHAR(64) NOT NULL, harbor_id UUID)");
        dsl.execute("CREATE TABLE rf_hoist (id UUID PRIMARY KEY, name VARCHAR(64) NOT NULL)");
        dsl.execute("CREATE TABLE rf_crane (id UUID PRIMARY KEY, label VARCHAR(64) NOT NULL)");
        dsl.execute("CREATE TABLE rf_crane_hoist (crane_id UUID NOT NULL, hoist_id UUID NOT NULL, "
            + "PRIMARY KEY (crane_id, hoist_id))");
        dsl.execute("CREATE TABLE rf_dock (id UUID PRIMARY KEY, label VARCHAR(64) NOT NULL)");
        dsl.execute("CREATE TABLE rf_slip (id UUID PRIMARY KEY, name VARCHAR(64) NOT NULL, dock_id UUID)");
        piers = dsl.meta().getTables(PIER_TABLE).getFirst();
        cranes = dsl.meta().getTables(CRANE_TABLE).getFirst();
        docks = dsl.meta().getTables(DOCK_TABLE).getFirst();
    }

    @AfterAll
    static void stopDatabase() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        Stream.of(LINK_TABLE, PIER_TABLE, CRANE_TABLE, SLIP_TABLE, DOCK_TABLE, HARBOR_TABLE, HOIST_TABLE)
            .forEach(table -> dsl.deleteFrom(DSL.table(DSL.name(table))).execute());
        pierExecutor = executor(piers, PierRow.class, RelationshipFilters.builder().toOne(HARBOR).build(),
            related(HARBOR_TABLE));
        craneExecutor = executor(cranes, OwnerRow.class,
            RelationshipFilters.builder()
                .joinTable(HOISTS, new RelationshipFilters.Link(LINK_TABLE, CRANE_COLUMN, HOIST_COLUMN))
                .build(),
            related(HOIST_TABLE));
        dockExecutor = executor(docks, OwnerRow.class,
            RelationshipFilters.builder().inverseKey(SLIPS, SLIP_TABLE, DOCK_COLUMN).build(), related(SLIP_TABLE));
    }

    @Test
    void shouldSelectThePiersOfTheHarborTheLeafMatches() {

        final UUID north = insert(HARBOR_TABLE, NORTH);
        final UUID south = insert(HARBOR_TABLE, "south");
        pier(P_NORTH, north);
        pier("p-south", south);
        pier("p-none", null);

        final FilterRequest filter = leaf(HARBOR + '.' + NAME, NORTH);

        assertThat(pierExecutor.findAll(filter, PIER_PAGE).content()).extracting(PierRow::label)
            .containsExactly(P_NORTH);
        assertThat(pierExecutor.count(filter)).isEqualTo(1L);
    }

    @Test
    void shouldReturnOneCraneOnceWhenSeveralOfItsHoistsMatch() {

        final UUID steel = insert(HOIST_TABLE, "steel-1");
        final UUID alloy = insert(HOIST_TABLE, "steel-2");
        final UUID wood = insert(HOIST_TABLE, "wood");
        final UUID both = crane(BOTH);
        final UUID one = crane("one");
        crane("none");
        link(both, steel);
        link(both, alloy);
        link(one, wood);
        link(one, steel);

        final FilterRequest filter
            = FilterRequest.of(FilterCriterion.of(HOISTS + '.' + NAME, Operator.STARTS_WITH, "steel"));

        assertThat(craneExecutor.findAll(filter, FIRST_PAGE).content()).extracting(OwnerRow::label)
            .containsExactlyInAnyOrder(BOTH, "one");
        assertThat(craneExecutor.count(filter)).isEqualTo(2L);
    }

    @Test
    void shouldSelectTheDocksWhoseChildrenMatchThroughTheInverseKey() {

        final UUID busy = dock(BUSY);
        final UUID quiet = dock("quiet");
        slip("a", busy);
        slip("a", busy);
        slip("b", quiet);

        final FilterRequest filter = leaf(SLIPS + '.' + NAME, "a");

        assertThat(dockExecutor.findAll(filter, FIRST_PAGE).content()).extracting(OwnerRow::label)
            .containsExactly(BUSY);
        assertThat(dockExecutor.count(filter)).isEqualTo(1L);
    }

    @Test
    void shouldSelectNoPierWhenNoRelatedRowMatchesUnderAnd() {

        pier(P_NORTH, insert(HARBOR_TABLE, NORTH));

        final FilterRequest filter = FilterRequest.of(List.of(leaf(HARBOR + '.' + NAME, ABSENT).criteria().getFirst(),
            FilterCriterion.of(LABEL, Operator.EQ, P_NORTH)), false);

        assertThat(pierExecutor.findAll(filter, PIER_PAGE).content()).isEmpty();
        assertThat(pierExecutor.count(filter)).isZero();
    }

    @Test
    void shouldIgnoreTheUnmatchedLeafUnderOr() {

        pier(P_NORTH, insert(HARBOR_TABLE, NORTH));
        pier(P_OTHER, null);

        final FilterRequest filter = FilterRequest.of(List.of(leaf(HARBOR + '.' + NAME, ABSENT).criteria().getFirst(),
            FilterCriterion.of(LABEL, Operator.EQ, P_OTHER)), true);

        assertThat(pierExecutor.findAll(filter, PIER_PAGE).content()).extracting(PierRow::label)
            .containsExactly(P_OTHER);
    }

    @Test
    void shouldRefuseLeafMatchingMoreRowsThanTheBound() {

        final JooqQueryExecutor<PierRow> flooded
            = executor(piers, PierRow.class, RelationshipFilters.builder().toOne(HARBOR).build(),
                (filter, limit) -> Stream.generate(UUID::randomUUID).limit(RelationshipFilters.MAX_ROWS + 1L).toList());

        assertThatThrownBy(() -> flooded.count(leaf(HARBOR + '.' + NAME, NORTH)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(String.valueOf(RelationshipFilters.MAX_ROWS));
    }

    @Test
    void shouldNotReachRelatedRowTheRelatedPortHides() {

        pier("p-secret", insert(HARBOR_TABLE, SECRET));

        final FilterRequest filter = leaf(HARBOR + '.' + NAME, SECRET);

        assertThat(pierExecutor.findAll(filter, PIER_PAGE).content()).isEmpty();
    }

    private static <E> JooqQueryExecutor<E> executor(
        final Table<?> table, final Class<E> type, final RelationshipFilters registered,
        final RelationshipFilters.RelatedRows related) {

        final Map<String, RelationshipFilters.RelatedRows> rows
            = Map.of(HARBOR, related, HOISTS, related, SLIPS, related);
        return new JooqQueryExecutor<>(dsl, table, type)
            .resolving(JooqRelationships.of(registered, JooqRelationshipLookups.of(dsl, rows)));
    }

    // Stands for the related entity's own output port: it applies the related table's own condition translation and
    // never offers the hidden row.
    private static RelationshipFilters.RelatedRows related(final String tableName) {

        return (filter, limit) -> {

            final Table<?> table = dsl.meta().getTables(tableName).getFirst();
            return dsl.select(table.field("id"))
                .from(table)
                .where(JooqConditionFactory.toCondition(table, filter))
                .and(table.field(NAME, String.class).ne(SECRET))
                .limit(limit)
                .fetch(table.field("id"));
        };
    }

    private static FilterRequest leaf(final String path, final String value) {

        return FilterRequest.of(FilterCriterion.of(path, Operator.EQ, value));
    }

    private static UUID insert(final String table, final String name) {

        final UUID id = UUID.randomUUID();
        dsl.insertInto(DSL.table(DSL.name(table)), DSL.field(DSL.name("id"), UUID.class),
            DSL.field(DSL.name(NAME), String.class)).values(id, name).execute();
        return id;
    }

    private static void pier(final String label, final UUID harbor) {

        dsl.insertInto(DSL.table(DSL.name(PIER_TABLE)), DSL.field(DSL.name("id"), UUID.class),
            DSL.field(DSL.name(LABEL), String.class), DSL.field(DSL.name("harbor_id"), UUID.class))
            .values(UUID.randomUUID(), label, harbor)
            .execute();
    }

    private static UUID crane(final String label) {

        return owner(CRANE_TABLE, label);
    }

    private static UUID dock(final String label) {

        return owner(DOCK_TABLE, label);
    }

    private static UUID owner(final String table, final String label) {

        final UUID id = UUID.randomUUID();
        dsl.insertInto(DSL.table(DSL.name(table)), DSL.field(DSL.name("id"), UUID.class),
            DSL.field(DSL.name(LABEL), String.class)).values(id, label).execute();
        return id;
    }

    private static void link(final UUID crane, final UUID hoist) {

        dsl.insertInto(DSL.table(DSL.name(LINK_TABLE)), DSL.field(DSL.name(CRANE_COLUMN), UUID.class),
            DSL.field(DSL.name(HOIST_COLUMN), UUID.class)).values(crane, hoist).execute();
    }

    private static void slip(final String name, final UUID dock) {

        dsl.insertInto(DSL.table(DSL.name(SLIP_TABLE)), DSL.field(DSL.name("id"), UUID.class),
            DSL.field(DSL.name(NAME), String.class), DSL.field(DSL.name(DOCK_COLUMN), UUID.class))
            .values(UUID.randomUUID(), name, dock)
            .execute();
    }

    /**
     * A row of an owner table, as the executor maps it.
     *
     * @param id    the primary key.
     * @param label what the owner is called.
     */
    record OwnerRow(UUID id, String label) {}

    /**
     * A row of the pier table, as the executor maps it.
     *
     * @param id       the primary key.
     * @param label    what the pier is called.
     * @param harborId the harbor the pier is in.
     */
    record PierRow(UUID id, String label, UUID harborId) {}
}
