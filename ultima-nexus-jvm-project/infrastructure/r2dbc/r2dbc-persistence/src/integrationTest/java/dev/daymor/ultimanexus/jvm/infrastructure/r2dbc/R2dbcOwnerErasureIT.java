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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving {@link R2dbcOwnerErasure} deletes an owner's rows and
 * the rows that depend on them, and nobody else's, against a live Postgres.
 *
 * <p>
 * The dependent table has no cascading foreign key, as in an application that
 * leaves referential actions to the application: the erasure has to remove the
 * children itself, before their parents.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
class R2dbcOwnerErasureIT {

    /** The owner whose rows are erased. */
    private static final String ALICE = "alice";

    /** The owner whose rows must survive. */
    private static final String BOB = "bob";

    /** The owner column of the parent table. */
    private static final String OWNER_COLUMN = "owner_name";

    /** The child column referencing its parent. */
    private static final String LIST_COLUMN = "list_id";

    /** The autowired reactive template the erasure runs against. */
    @Autowired
    private R2dbcEntityTemplate template;

    @BeforeEach
    void setUp() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS erasure_list (id UUID PRIMARY KEY, owner_name VARCHAR(64))")
            .then()
            .then(template.getDatabaseClient()
                .sql("CREATE TABLE IF NOT EXISTS erasure_item (id UUID PRIMARY KEY, " + LIST_COLUMN + " UUID)")
                .then())
            .then(template.getDatabaseClient().sql("DELETE FROM erasure_item").then())
            .then(template.getDatabaseClient().sql("DELETE FROM erasure_list").then())
            .block();
    }

    @Test
    void shouldDeleteTheOwnersRowsAndTheirDependentsOnly() {

        final ListRow alices = template.insert(new ListRow(UUID.randomUUID(), ALICE)).block();
        final ListRow bobs = template.insert(new ListRow(UUID.randomUUID(), BOB)).block();
        template.insert(new ItemRow(UUID.randomUUID(), alices.id())).block();
        template.insert(new ItemRow(UUID.randomUUID(), alices.id())).block();
        final ItemRow kept = template.insert(new ItemRow(UUID.randomUUID(), bobs.id())).block();

        StepVerifier.create(R2dbcOwnerErasure.erase(template, ListRow.class, OWNER_COLUMN, ALICE,
            List.of(new R2dbcOwnerErasure.Dependent(ItemRow.class, LIST_COLUMN)))).expectNext(1L).verifyComplete();

        assertThat(template.select(ListRow.class).all().collectList().block()).extracting(ListRow::id)
            .containsExactly(bobs.id());
        assertThat(template.select(ItemRow.class).all().collectList().block()).extracting(ItemRow::id)
            .containsExactly(kept.id());
    }

    @Test
    void shouldDeleteWithoutDependentsWhenNoneAreDeclared() {

        template.insert(new ListRow(UUID.randomUUID(), ALICE)).block();

        StepVerifier.create(R2dbcOwnerErasure.erase(template, ListRow.class, OWNER_COLUMN, ALICE, List.of()))
            .expectNext(1L)
            .verifyComplete();
    }

    @Test
    void shouldEraseNothingWhenTheOwnerOwnsNothing() {

        template.insert(new ListRow(UUID.randomUUID(), BOB)).block();

        StepVerifier.create(R2dbcOwnerErasure.erase(template, ListRow.class, OWNER_COLUMN, ALICE,
            List.of(new R2dbcOwnerErasure.Dependent(ItemRow.class, LIST_COLUMN)))).expectNext(0L).verifyComplete();
        assertThat(template.select(ListRow.class).count().block()).isEqualTo(1L);
    }

    /**
     * A parent row owned by one subject.
     *
     * @param id    the primary key.
     * @param owner the owning subject.
     */
    @Table("erasure_list")
    record ListRow(@Id UUID id, @Column(OWNER_COLUMN) String owner) {}

    /**
     * A child row pointing at its parent.
     *
     * @param id     the primary key.
     * @param listId the parent's key.
     */
    @Table("erasure_item")
    record ItemRow(@Id UUID id, @Column(LIST_COLUMN) UUID listId) {}
}
