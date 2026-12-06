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
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.ChildLinks;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalLinks;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test of {@link R2dbcRelationRows} against a live PostgreSQL.
 *
 * <p>
 * The cases decide what a wholesale replacement of a collection promises: the supplied ids become the owner's whole
 * membership (links of other owners untouched), an empty collection clears it, a repeated id is one link, and a child
 * whose foreign key is {@code NOT NULL} cannot be orphaned.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
class R2dbcRelationRowsIT {

    /** The child table whose foreign key may be null. */
    private static final String CHILD_TABLE = "rel_child";

    /** The child table whose foreign key is required. */
    private static final String REQUIRED_TABLE = "rel_required_child";

    /** The foreign-key column of both child tables. */
    private static final String PARENT_COLUMN = "parent_id";

    /** The join table's column holding the related row. */
    private static final String TAG_COLUMN = "tag_id";

    /** The opening of the statement seeding a child. */
    private static final String INSERT_INTO = "INSERT INTO ";

    /** The join table of the cases. */
    private static final RelationalLinks LINKS = new RelationalLinks("rel_track_tag", "track_id", TAG_COLUMN);

    /** The child table of the cases, whose foreign key may be null. */
    private static final ChildLinks CHILDREN = new ChildLinks(CHILD_TABLE, "id", PARENT_COLUMN);

    /** The child table of the cases, whose foreign key is required. */
    private static final ChildLinks REQUIRED_CHILDREN = new ChildLinks(REQUIRED_TABLE, "id", PARENT_COLUMN);

    /** The autowired reactive template the writer runs against. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The client the cases seed and read through. */
    private DatabaseClient client;

    /** The writer under test. */
    private R2dbcRelationRows rows;

    @BeforeEach
    void setUp() {

        client = template.getDatabaseClient();
        client
            .sql("CREATE TABLE IF NOT EXISTS rel_track_tag (track_id UUID NOT NULL, tag_id UUID NOT NULL, "
                + "PRIMARY KEY (track_id, tag_id))")
            .then()
            .then(client.sql("CREATE TABLE IF NOT EXISTS rel_child (id UUID PRIMARY KEY, parent_id UUID)").then())
            .then(client
                .sql("CREATE TABLE IF NOT EXISTS rel_required_child (id UUID PRIMARY KEY, parent_id UUID NOT NULL)")
                .then())
            .then(client.sql("DELETE FROM rel_track_tag").then())
            .then(client.sql("DELETE FROM rel_child").then())
            .then(client.sql("DELETE FROM rel_required_child").then())
            .block();
        rows = new R2dbcRelationRows(client);
    }

    @Test
    void shouldMakeTheSuppliedIdsTheWholeMembershipOfTheOwnerOnly() {

        final UUID owner = UUID.randomUUID();
        final UUID other = UUID.randomUUID();
        final UUID kept = UUID.randomUUID();
        final UUID dropped = UUID.randomUUID();
        final UUID added = UUID.randomUUID();
        rows.replaceLinks(LINKS, owner, List.of(kept, dropped)).block();
        rows.replaceLinks(LINKS, other, List.of(dropped)).block();

        StepVerifier.create(rows.replaceLinks(LINKS, owner, List.of(kept, added))).verifyComplete();

        assertThat(linked(owner)).containsExactlyInAnyOrder(kept, added);
        assertThat(linked(other)).as("another owner's links are untouched").containsExactly(dropped);
    }

    @Test
    void shouldClearTheMembershipWhenTheSuppliedCollectionIsEmpty() {

        final UUID owner = UUID.randomUUID();
        rows.replaceLinks(LINKS, owner, List.of(UUID.randomUUID())).block();

        StepVerifier.create(rows.replaceLinks(LINKS, owner, List.of())).verifyComplete();

        assertThat(linked(owner)).isEmpty();
    }

    @Test
    void shouldStoreRepeatedIdOnce() {

        final UUID owner = UUID.randomUUID();
        final UUID tag = UUID.randomUUID();

        StepVerifier.create(rows.replaceLinks(LINKS, owner, List.of(tag, tag))).verifyComplete();

        assertThat(linked(owner)).containsExactly(tag);
    }

    @Test
    void shouldReparentTheChildrenAndDetachTheOthers() {

        final UUID owner = UUID.randomUUID();
        final UUID kept = child(CHILD_TABLE, owner);
        final UUID detached = child(CHILD_TABLE, owner);
        final UUID adopted = child(CHILD_TABLE, null);
        final UUID foreign = child(CHILD_TABLE, UUID.randomUUID());

        StepVerifier.create(rows.replaceChildren(CHILDREN, owner, Set.of(kept, adopted))).verifyComplete();

        assertThat(parentOf(CHILD_TABLE, kept)).isEqualTo(owner);
        assertThat(parentOf(CHILD_TABLE, adopted)).isEqualTo(owner);
        assertThat(parentOf(CHILD_TABLE, detached)).as("the child left out is detached").isNull();
        assertThat(parentOf(CHILD_TABLE, foreign)).as("another parent's child is untouched")
            .isNotNull()
            .isNotEqualTo(owner);
    }

    @Test
    void shouldDetachEveryChildWhenTheSuppliedCollectionIsEmpty() {

        final UUID owner = UUID.randomUUID();
        final UUID first = child(CHILD_TABLE, owner);

        StepVerifier.create(rows.replaceChildren(CHILDREN, owner, Set.of())).verifyComplete();

        assertThat(parentOf(CHILD_TABLE, first)).isNull();
    }

    @Test
    void shouldRefuseToOrphanRequiredChildren() {

        final UUID owner = UUID.randomUUID();
        final UUID first = child(REQUIRED_TABLE, owner);

        StepVerifier.create(rows.replaceChildren(REQUIRED_CHILDREN, owner, Set.of()))
            .expectError(DataIntegrityViolationException.class)
            .verify();
        assertThat(parentOf(REQUIRED_TABLE, first)).isEqualTo(owner);
    }

    private List<UUID> linked(final UUID owner) {

        return client.sql("SELECT tag_id FROM rel_track_tag WHERE track_id = :owner")
            .bind("owner", owner)
            .map(row -> Objects.requireNonNull(row.get(TAG_COLUMN, UUID.class)))
            .all()
            .collectList()
            .block();
    }

    private UUID child(final String table, final UUID parent) {

        final UUID id = UUID.randomUUID();

        if (parent == null) {

            client.sql(INSERT_INTO + table + " (id) VALUES (:id)").bind("id", id).then().block();
        } else {

            client.sql(INSERT_INTO + table + " (id, parent_id) VALUES (:id, :parent)")
                .bind("id", id)
                .bind("parent", parent)
                .then()
                .block();
        }
        return id;
    }

    private UUID parentOf(final String table, final UUID id) {

        return client.sql("SELECT parent_id FROM " + table + " WHERE id = :id")
            .bind("id", id)
            .map(row -> Optional.ofNullable(row.get(PARENT_COLUMN, UUID.class)))
            .one()
            .block()
            .orElse(null);
    }
}
