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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.ChildLinks;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalLinks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test of {@link JdbcRelationRows} against a live PostgreSQL.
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
@JdbcTest
@Import(JdbcConditionalWriterIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcRelationRowsIT {

    /** The child table whose foreign key may be null. */
    private static final String CHILD_TABLE = "rel_child";

    /** The child table whose foreign key is required. */
    private static final String REQUIRED_TABLE = "rel_required_child";

    /** The foreign-key column of both child tables. */
    private static final String PARENT_COLUMN = "parent_id";

    /** The join table of the cases. */
    private static final RelationalLinks LINKS = new RelationalLinks("rel_track_tag", "track_id", "tag_id");

    /** The child table of the cases, whose foreign key may be null. */
    private static final ChildLinks CHILDREN = new ChildLinks(CHILD_TABLE, "id", PARENT_COLUMN);

    /** The child table of the cases, whose foreign key is required. */
    private static final ChildLinks REQUIRED_CHILDREN = new ChildLinks(REQUIRED_TABLE, "id", PARENT_COLUMN);

    /** The autowired named-parameter operations. */
    @Autowired
    private NamedParameterJdbcOperations jdbc;

    /** The writer under test. */
    private JdbcRelationRows rows;

    @BeforeEach
    void setUp() {

        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS rel_track_tag (track_id UUID NOT NULL, tag_id UUID NOT NULL, "
                + "PRIMARY KEY (track_id, tag_id))");
        jdbc.getJdbcOperations().execute("CREATE TABLE IF NOT EXISTS rel_child (id UUID PRIMARY KEY, parent_id UUID)");
        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS rel_required_child (id UUID PRIMARY KEY, parent_id UUID NOT NULL)");
        jdbc.getJdbcOperations().execute("DELETE FROM rel_track_tag");
        jdbc.getJdbcOperations().execute("DELETE FROM rel_child");
        jdbc.getJdbcOperations().execute("DELETE FROM rel_required_child");
        rows = new JdbcRelationRows(jdbc);
    }

    @Test
    void shouldMakeTheSuppliedIdsTheWholeMembershipOfTheOwnerOnly() {

        final UUID owner = UUID.randomUUID();
        final UUID other = UUID.randomUUID();
        final UUID kept = UUID.randomUUID();
        final UUID dropped = UUID.randomUUID();
        final UUID added = UUID.randomUUID();
        rows.replaceLinks(LINKS, owner, List.of(kept, dropped));
        rows.replaceLinks(LINKS, other, List.of(dropped));

        rows.replaceLinks(LINKS, owner, List.of(kept, added));

        assertThat(linked(owner)).containsExactlyInAnyOrder(kept, added);
        assertThat(linked(other)).as("another owner's links are untouched").containsExactly(dropped);
    }

    @Test
    void shouldClearTheMembershipWhenTheSuppliedCollectionIsEmpty() {

        final UUID owner = UUID.randomUUID();
        rows.replaceLinks(LINKS, owner, List.of(UUID.randomUUID()));

        rows.replaceLinks(LINKS, owner, List.of());

        assertThat(linked(owner)).isEmpty();
    }

    @Test
    void shouldStoreRepeatedIdOnce() {

        final UUID owner = UUID.randomUUID();
        final UUID tag = UUID.randomUUID();

        rows.replaceLinks(LINKS, owner, List.of(tag, tag));

        assertThat(linked(owner)).containsExactly(tag);
    }

    @Test
    void shouldReparentTheChildrenAndDetachTheOthers() {

        final UUID owner = UUID.randomUUID();
        final UUID kept = child(CHILD_TABLE, owner);
        final UUID detached = child(CHILD_TABLE, owner);
        final UUID adopted = child(CHILD_TABLE, null);
        final UUID foreign = child(CHILD_TABLE, UUID.randomUUID());

        rows.replaceChildren(CHILDREN, owner, Set.of(kept, adopted));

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

        rows.replaceChildren(CHILDREN, owner, Set.of());

        assertThat(parentOf(CHILD_TABLE, first)).isNull();
    }

    @Test
    void shouldRefuseToOrphanRequiredChildren() {

        final UUID owner = UUID.randomUUID();
        final UUID first = child(REQUIRED_TABLE, owner);

        assertThatThrownBy(() -> rows.replaceChildren(REQUIRED_CHILDREN, owner, Set.of()))
            .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(parentOf(REQUIRED_TABLE, first)).isEqualTo(owner);
    }

    private List<UUID> linked(final UUID owner) {

        return jdbc.getJdbcOperations()
            .queryForList("SELECT tag_id FROM rel_track_tag WHERE track_id = ?", UUID.class, owner);
    }

    private UUID child(final String table, final UUID parent) {

        final UUID id = UUID.randomUUID();
        jdbc.getJdbcOperations().update("INSERT INTO " + table + " (id, parent_id) VALUES (?, ?)", id, parent);
        return id;
    }

    private UUID parentOf(final String table, final UUID id) {

        return jdbc.getJdbcOperations()
            .queryForObject("SELECT parent_id FROM " + table + " WHERE id = ?", UUID.class, id);
    }
}
