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
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.annotation.Id;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving {@link JdbcOwnedRows#lock(Object, OwnershipScope)} locks a row only within a
 * scope, and that the owner's rows are erased even when they reference each other, against a live PostgreSQL.
 *
 * <p>
 * The lock is what an owned entity's change or removal by id starts from, so the database — not a check made
 * before the write — decides whether the row is the caller's. Each lock runs in its own transaction, as a
 * service call would.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@JdbcTest
@Import(JdbcConditionalWriterIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcOwnedRowsIT {

    /** The subject owning the seeded note. */
    private static final String ALICE = "alice";

    /** The mapped property holding a note's owner. */
    private static final String OWNER = "owner";

    /** How many folders the self-referencing test chains together. */
    private static final long CHAIN = 3;

    /** The autowired Spring Data JDBC entry point. */
    @Autowired
    private JdbcAggregateOperations template;

    /** The autowired named-parameter operations. */
    @Autowired
    private NamedParameterJdbcOperations jdbc;

    /** The autowired transaction manager each lock runs under. */
    @Autowired
    private PlatformTransactionManager transactionManager;

    /** Runs each lock in its own transaction. */
    private TransactionTemplate transactions;

    /** The owned-row access under test. */
    private JdbcOwnedRows<NoteRow> rows;

    @BeforeEach
    void setUp() {

        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS owned_note (id UUID PRIMARY KEY, owner VARCHAR(64))");
        jdbc.getJdbcOperations().execute("DELETE FROM owned_note");
        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS owned_folder (id UUID PRIMARY KEY, owner VARCHAR(64), "
                + "parent UUID REFERENCES owned_folder (id))");
        jdbc.getJdbcOperations().execute("DELETE FROM owned_folder");
        transactions = new TransactionTemplate(transactionManager);
        rows = new JdbcOwnedRows<>(template, jdbc, NoteRow.class, OWNER, "");
    }

    @Test
    void shouldLockRowOnlyWithinScope() {

        final NoteRow note = template.insert(new NoteRow(UUID.randomUUID(), ALICE));

        final List<Boolean> locked = List.of(lock(note.id(), OwnershipScope.ownedOnly(ALICE)),
            lock(note.id(), OwnershipScope.ownedOnly("bob")), lock(UUID.randomUUID(), OwnershipScope.ownedOnly(ALICE)));

        assertThat(locked).as("the owner's row, another subject's view of it, an absent id")
            .containsExactly(true, false, false);
    }

    @Test
    void shouldEraseOnlyTheOwnersRows() {

        template.insert(new NoteRow(UUID.randomUUID(), ALICE));
        template.insert(new NoteRow(UUID.randomUUID(), ALICE));
        final NoteRow bobs = template.insert(new NoteRow(UUID.randomUUID(), "bob"));

        final long erased = Objects.requireNonNull(transactions.execute(status -> rows.eraseOwnedBy(ALICE)));

        assertThat(erased).isEqualTo(2);
        assertThat(template.findAll(NoteRow.class)).extracting(NoteRow::id).containsExactly(bobs.id());
    }

    @Test
    void shouldEraseRowsThatReferenceEachOtherAndKeepOthers() {

        final FolderRow top = template.insert(new FolderRow(UUID.randomUUID(), ALICE, null));
        final FolderRow middle = template.insert(new FolderRow(UUID.randomUUID(), ALICE, top.id()));
        template.insert(new FolderRow(UUID.randomUUID(), ALICE, middle.id()));
        final FolderRow bobs = template.insert(new FolderRow(UUID.randomUUID(), "bob", null));
        final JdbcOwnedRows<FolderRow> folders = new JdbcOwnedRows<>(template, jdbc, FolderRow.class, OWNER, "");

        final long erased
            = Objects.requireNonNull(transactions.execute(status -> folders.eraseOwnedBy(ALICE, "parent")));

        assertThat(erased).isEqualTo(CHAIN);
        assertThat(template.findAll(FolderRow.class)).extracting(FolderRow::id).containsExactly(bobs.id());
    }

    private boolean lock(final UUID id, final OwnershipScope scope) {

        return Objects.requireNonNull(transactions.execute(status -> rows.lock(id, scope)));
    }

    /**
     * A note owned by one subject.
     *
     * @param id    the primary key.
     * @param owner the owning subject.
     */
    @Table("owned_note")
    record NoteRow(@Id UUID id, String owner) {}

    /**
     * A folder that may sit inside another folder of the same owner.
     *
     * @param id     the primary key.
     * @param owner  the owning subject.
     * @param parent the folder it sits in, or {@code null} at the top.
     */
    @Table("owned_folder")
    record FolderRow(@Id UUID id, String owner, @Nullable UUID parent) {}
}
