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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.data.annotation.Id;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;

@DataR2dbcTest
class R2dbcProjectionReaderIT {

    /** The first courier. */
    private static final String ALICE = "alice";

    /** The second courier, whose rows the first must never read. */
    private static final String BOB = "bob";

    /** The label column and projection component. */
    private static final String LABEL = "label";

    /** The column the projections leave out. */
    private static final String SECRET = "secret";

    /** The owner column the scope narrows on. */
    private static final String OWNER = "owner";

    /** The connection method that carries the SQL text. */
    private static final String CREATE_STATEMENT = "createStatement";

    /** The page size of the paged reads. */
    private static final int PAGE_SIZE = 2;

    /** The rows seeded for the first courier. */
    private static final int ALICE_ROWS = 3;

    /** The autowired template the reader runs against. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The statements the capturing template has sent. */
    private final List<String> sent = new CopyOnWriteArrayList<>();

    /** The id of the first courier's row labelled {@code a}. */
    private UUID aliceFirst;

    /** The id of the second courier's row. */
    private UUID bobRow;

    @BeforeEach
    void setUp() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS locker_row (id UUID PRIMARY KEY, label VARCHAR(64), secret VARCHAR(64),"
                + " owner VARCHAR(64))")
            .then()
            .then(template.getDatabaseClient().sql("DELETE FROM locker_row").then())
            .block();
        aliceFirst = seed("a", ALICE);
        seed("b", ALICE);
        seed("c", ALICE);
        bobRow = seed("d", BOB);
        sent.clear();
    }

    @Test
    void shouldSelectOnlyTheProjectedColumnsWhenReadingOneRow() {

        final Mono<Slim> read = reader(Slim.class).findOne(Criteria.where("id").is(aliceFirst));

        StepVerifier.create(read).expectNext(new Slim(aliceFirst, "a")).verifyComplete();
        assertThat(sent).isNotEmpty().noneMatch(sql -> sql.toLowerCase(Locale.ROOT).contains(SECRET));
    }

    @Test
    void shouldSelectOnlyTheProjectedColumnsWhenReadingOnePage() {

        final Mono<Page<Slim>> read = reader(Slim.class).findPage(scope(ALICE), query(Order.unsorted()));

        StepVerifier.create(read).expectNextCount(1).verifyComplete();
        assertThat(sent).isNotEmpty().noneMatch(sql -> sql.toLowerCase(Locale.ROOT).contains(SECRET));
    }

    @Test
    void shouldNotReadAnotherOwnersRowWhenTheScopeNarrowsTheLookup() {

        final Mono<Slim> read = reader(Slim.class).findOne(Criteria.where("id").is(bobRow).and(scope(ALICE)));

        StepVerifier.create(read).verifyComplete();
    }

    @Test
    void shouldReadTheRowWhenTheScopeAdmitsIt() {

        final Mono<Slim> read = reader(Slim.class).findOne(Criteria.where("id").is(bobRow).and(scope(BOB)));

        StepVerifier.create(read).expectNext(new Slim(bobRow, "d")).verifyComplete();
    }

    @Test
    void shouldPageOnlyTheScopedRowsWhenTotalRequested() {

        final FindAllQuery<LockerRow> query
            = FindAllQuery.of(new OffsetPageRequest(1, PAGE_SIZE, true), Order.<LockerRow>by(Sort.asc(LABEL)));

        StepVerifier.create(reader(Slim.class).findPage(scope(ALICE), query)).assertNext(page -> {

            assertThat(page.content()).extracting(Slim::label).containsExactly("a", "b");
            assertThat(page.totalElements()).isEqualTo(ALICE_ROWS);
        }).verifyComplete();
    }

    @Test
    void shouldLeaveTheStandingFilterInForceWhenReadingOneRow() {

        final R2dbcProjectionReader<LockerRow, Slim> hidingA
            = new R2dbcProjectionReader<>(template, LockerRow.class, Slim.class, Criteria.where(LABEL).not("a"));

        StepVerifier.create(hidingA.findOne(Criteria.where("id").is(aliceFirst))).verifyComplete();
    }

    @Test
    void shouldContinueAfterTheCursorWhenWalkingTheScopedRows() {

        final FindAllQuery<LockerRow> first
            = FindAllQuery.of(PageRequest.initialCursor(PAGE_SIZE, false), Order.<LockerRow>by(Sort.asc(LABEL)));
        final R2dbcProjectionReader<LockerRow, Slim> reader = reader(Slim.class);

        final Mono<Page<Slim>> second = reader.findPage(scope(ALICE), first).flatMap(page -> {

            final CursorPage<Slim> cursorPage = (CursorPage<Slim>) page;
            assertThat(cursorPage.content()).extracting(Slim::label).containsExactly("a", "b");
            return reader.findPage(scope(ALICE), FindAllQuery.of(cursorPage.nextPageRequest(), first.order()));
        });

        StepVerifier.create(second)
            .assertNext(page -> assertThat(page.content()).extracting(Slim::label).containsExactly("c"))
            .verifyComplete();
    }

    @Test
    void shouldRefuseTheCursorWhenTheProjectionLacksTheId() {

        final FindAllQuery<LockerRow> first
            = FindAllQuery.of(PageRequest.initialCursor(PAGE_SIZE, false), Order.<LockerRow>by(Sort.asc(LABEL)));

        StepVerifier.create(reader(LabelOnly.class).findPage(scope(ALICE), first))
            .expectError(InvalidInputException.class)
            .verify();
    }

    private static Criteria scope(final String owner) {

        return Criteria.where(OWNER).is(owner);
    }

    private static FindAllQuery<LockerRow> query(final Order<LockerRow> order) {

        return FindAllQuery.of(new OffsetPageRequest(1, PAGE_SIZE, false), order);
    }

    private <P> R2dbcProjectionReader<LockerRow, P> reader(final Class<P> projection) {

        final R2dbcEntityTemplate capturing
            = new R2dbcEntityTemplate(capturing(template.getDatabaseClient().getConnectionFactory()));
        return new R2dbcProjectionReader<>(capturing, LockerRow.class, projection, Criteria.empty());
    }

    private ConnectionFactory capturing(final ConnectionFactory delegate) {

        return new ConnectionFactory() {

            @Override
            public Publisher<? extends Connection> create() {

                return Mono.from(delegate.create()).map(R2dbcProjectionReaderIT.this::recording);
            }

            @Override
            public ConnectionFactoryMetadata getMetadata() {

                return delegate.getMetadata();
            }
        };
    }

    private Connection recording(final Connection connection) {

        return (Connection) Proxy.newProxyInstance(Thread.currentThread().getContextClassLoader(), new Class<?>[] {
            Connection.class
        }, (proxy, method, args) -> {

            recordStatement(method.getName(), args);

            try {

                return method.invoke(connection, args);
            } catch (final InvocationTargetException ex) {

                throw ex.getCause();
            }
        });
    }

    private void recordStatement(final String methodName, final Object... args) {

        if (CREATE_STATEMENT.equals(methodName)) {

            sent.add(String.valueOf(args[0]));
        }
    }

    private UUID seed(final String label, final String owner) {

        final UUID id = UUID.randomUUID();
        template.insert(new LockerRow(id, label, "classified", owner)).block();
        return id;
    }

    /**
     * The mapped row, with a column no projection takes.
     *
     * @param id     the primary key.
     * @param label  the label.
     * @param secret the column the projections leave out.
     * @param owner  the owning courier.
     */
    @Table("locker_row")
    private record LockerRow(
        @Id UUID id, @Column(LABEL) String label, @Column(SECRET) String secret, @Column(OWNER) String owner) {}

    /**
     * A projection carrying the id and the label.
     *
     * @param id    the primary key.
     * @param label the label.
     */
    private record Slim(UUID id, String label) {}

    /**
     * A projection without the id.
     *
     * @param label the label.
     */
    private record LabelOnly(String label) {}
}
