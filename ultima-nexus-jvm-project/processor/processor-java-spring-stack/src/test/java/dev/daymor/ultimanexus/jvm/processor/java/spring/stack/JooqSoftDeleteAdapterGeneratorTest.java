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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the soft delete {@link JooqOutputAdapterGenerator} emits for a soft-deleting entity.
 *
 * <p>
 * jOOQ has no soft delete, so a delete that is left as the plain {@code DELETE FROM} silently removes a row the entity
 * declared recoverable. The cases below decide the replacement: the delete flags the row, every read and write is
 * confined to the visible rows, and an entity that is restorable also restores and lists its trash.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqSoftDeleteAdapterGeneratorTest {

    /** The conjunction of a statement's condition. */
    private static final String AND = ".and(";

    /** The by-id match confined to the visible rows. */
    private static final String BY_AND_VISIBLE = "Tables.ACCOUNT.ID.eq(id).and(Tables.ACCOUNT.DELETED.isFalse())";

    /** The by-id match confined to the soft-deleted rows. */
    private static final String BY_AND_HIDDEN = "Tables.ACCOUNT.ID.eq(id).and(Tables.ACCOUNT.DELETED.isTrue())";

    /** The conjunction confining a condition to the visible rows. */
    private static final String AND_VISIBLE = AND + "Tables.ACCOUNT.DELETED.isFalse())";

    /** The conjunction confining a condition to the soft-deleted rows. */
    private static final String AND_HIDDEN = AND + "Tables.ACCOUNT.DELETED.isTrue())";

    /** The signature of the lookup by id. */
    private static final String FIND_BY_ID = "findById(final UUID id)";

    /** The opening of a statement's condition. */
    private static final String WHERE = ".where(";

    /** The flag column of the entity's table. */
    private static final String DELETED = "DELETED";

    /** The visible rows of the entity's table. */
    private static final String VISIBLE = "Tables.ACCOUNT.DELETED.isFalse()";

    /** The by-id match of the entity's table. */
    private static final String BY_ID = "Tables.ACCOUNT.ID.eq(id)";

    /** The filter a hard-deleting entity never carries. */
    private static final String NOT_FILTERED = "isFalse";

    /** The flag written by the insert part of a replacement. */
    private static final String FLAG_FALSE = "DELETED, false";

    /** The signature of the delete implementation. */
    private static final String DELETE_SIGNATURE = "public void deleteById(final UUID id)";

    /** The signature of the replacement. */
    private static final String SAVE_SIGNATURE = "public AccountEntity save(final AccountEntity model)";

    /** The signature of the update implementation. */
    private static final String UPDATE_SIGNATURE = "public AccountEntity updateById(final UUID id";

    /** The signature of the snapshot loader the restore evaluates its precondition through. */
    private static final String SNAPSHOT_SIGNATURE = "loadVersionSnapshotIncludingDeleted(final UUID id)";

    /** The restore port an adapter of a restorable entity fulfils. */
    private static final String RESTORE_PORT = "OutputPortRestoreById<UUID>";

    /** The not-found signal of a write that matched no visible row. */
    private static final String NOT_FOUND = "if (written == 0)";

    @Test
    void shouldFlagTheRowInsteadOfDeletingItWhenSoftDeleted() {

        final String delete
            = bodyOf(generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, false)), DELETE_SIGNATURE);

        assertThat(delete).as("the delete flags the visible row")
            .contains("dsl.update(Tables.ACCOUNT).set(Tables.ACCOUNT.DELETED, true).where("
                + BY_ID
                + AND
                + VISIBLE
                + ")).execute();");
        assertThat(delete).as("no row is removed").doesNotContain("deleteFrom");
    }

    @Test
    void shouldKeepPlainDeleteWhenNotSoftDeleted() {

        final String code = generate(SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JOOQ));

        assertThat(code).as("an entity that does not soft-delete is untouched")
            .contains("dsl.deleteFrom(Tables.ACCOUNT).where(" + BY_ID + ").execute()")
            .doesNotContain(DELETED)
            .doesNotContain(NOT_FILTERED);
    }

    @Test
    void shouldConfineEveryReadPathToVisibleRowsWhenSoftDeleted() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, false));

        assertThat(code).as("the page, count and aggregate executor")
            .contains("new JooqQueryExecutor<>(dsl, table, AccountEntity.class, " + VISIBLE + ")");
        assertThat(bodyOf(code, FIND_BY_ID)).as("a lookup by id").contains(BY_AND_VISIBLE);
        assertThat(bodyOf(code, "existsById(final UUID id)")).as("an existence check").contains(BY_AND_VISIBLE);
    }

    @Test
    void shouldLeaveTheExecutorUnconfinedWhenNotSoftDeleted() {

        final String code = generate(SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JOOQ));

        assertThat(code).contains("new JooqQueryExecutor<>(dsl, table, AccountEntity.class)");
        assertThat(bodyOf(code, FIND_BY_ID)).doesNotContain(NOT_FILTERED);
    }

    @Test
    void shouldWriteOnlyVisibleRowsWhenSoftDeletedEntityIsUpdated() {

        final String update
            = bodyOf(generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, false)), UPDATE_SIGNATURE);

        assertThat(update).as("the update statement itself carries the visibility")
            .contains(WHERE + BY_AND_VISIBLE + ")")
            .as("a hidden row is reported as absent")
            .contains(NOT_FOUND)
            .contains("new NotFoundException(AccountEntity.class, id)");
    }

    @Test
    void shouldWriteOnlyVisibleRowsWhenSoftDeletedEntityIsReplaced() {

        final String save
            = bodyOf(generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, false)), SAVE_SIGNATURE);

        assertThat(save).as("a row is created live").contains(".set(Tables.ACCOUNT.DELETED, false)");
        assertThat(save).as("a conflict updates the row only while it is visible")
            .contains(".doUpdate()")
            .contains(WHERE + VISIBLE + ")")
            .as("a hidden row is reported as absent, not rewritten")
            .contains(NOT_FOUND);
    }

    @Test
    void shouldCreateRowsLiveOnlyInTheInsertWhenSoftDeletedEntityIsReplaced() {

        final String save
            = bodyOf(generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, false)), SAVE_SIGNATURE);
        final int conflict = save.indexOf(".onConflict");

        assertThat(save.indexOf(FLAG_FALSE)).as("the flag is written by the insert part alone")
            .isNotNegative()
            .isLessThan(conflict);
        assertThat(save.substring(conflict)).doesNotContain(FLAG_FALSE);
    }

    @Test
    void shouldNotAddFlagToTheInsertWhenNotSoftDeleted() {

        final String save
            = bodyOf(generate(SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JOOQ)), SAVE_SIGNATURE);

        assertThat(save).doesNotContain(DELETED);
    }

    @Test
    void shouldWriteOnlyVisibleRowsWhenConditionalWriteTargetsHiddenRow() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, false));

        assertThat(bodyOf(code, "public Optional<AccountEntity> updateByIdIf(")).contains(AND_VISIBLE);
        assertThat(bodyOf(code, "public Optional<AccountEntity> updateFieldsByIdIf(")).contains(AND_VISIBLE);
    }

    @Test
    void shouldRestoreAndListTheTrashWhenRestorable() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, true);
        final String code = generate(metadata);

        assertThat(generatePort(metadata)).as("the restore port").contains(RESTORE_PORT);
        assertThat(generatePort(metadata)).as("the trash port")
            .contains("OutputPortFindAllDeleted<UUID, AccountEntity>")
            .contains("Optional<VersionSnapshot> loadVersionSnapshotIncludingDeleted(final UUID id);");
        assertThat(bodyOf(code, "public void restoreById(final UUID id)")).as("restore matches only a deleted row")
            .contains("dsl.update(Tables.ACCOUNT).set(Tables.ACCOUNT.DELETED, false).where("
                + BY_ID
                + AND_HIDDEN
                + ").execute();");
        assertThat(bodyOf(code, "public List<AccountEntity> findAllDeleted()"))
            .as("the trash is listed past the restriction")
            .contains("where(Tables.ACCOUNT.DELETED.isTrue()).orderBy(Tables.ACCOUNT.ID)");
        assertThat(bodyOf(code, SNAPSHOT_SIGNATURE))
            .as("a live row has no snapshot to restore from, so restoring it is not found")
            .contains(BY_AND_HIDDEN)
            .contains("new VersionSnapshot(null, null)");
    }

    @Test
    void shouldMapTheTrashToTheDomainModelWhenTheEntityIsMapped() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeletingMapped(OutputAdapterKind.JOOQ, true));

        assertThat(bodyOf(code, "public List<Account> findAllDeleted()"))
            .contains(".fetchInto(AccountEntity.class).stream().map(entityMapper::toDomain).toList()");
    }

    @Test
    void shouldNotRestoreWhenNotRestorable() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, false);

        assertThat(generate(metadata)).doesNotContain("restoreById").doesNotContain("findAllDeleted");
        assertThat(generatePort(metadata)).doesNotContain(RESTORE_PORT)
            .doesNotContain("loadVersionSnapshotIncludingDeleted");
    }

    @Test
    void shouldEmitNoSoftDeleteForAnOwnedEntityWhichThePreconditionRefuses() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeletingOwned(OutputAdapterKind.JOOQ));

        // FlagSoftDeletePrecondition fails the compilation with its diagnostic; the generator must not add a
        // processor stack trace to it, and must not half-apply a soft delete that the owned ports cannot narrow.
        assertThat(code).as("generation completes, without the flag").doesNotContain(DELETED);
    }

    private static String generate(final EntityMetadata metadata) {

        return generateFiles(metadata)[1];
    }

    private static String generatePort(final EntityMetadata metadata) {

        return generateFiles(metadata)[0];
    }

    private static String[] generateFiles(final EntityMetadata metadata) {

        return new JooqOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled(), "com.example.jooq").generate()
            .stream()
            .map(JavaFile::toString)
            .toArray(String[]::new);
    }

    // Slices the generated source from a method signature to the closing brace of its body, so an assertion is
    // about one method rather than the whole file.
    private static String bodyOf(final String code, final String signature) {

        final int start = code.indexOf(signature);

        assertThat(start).as("the generated source declares " + signature).isNotNegative();

        final int end = code.indexOf("\n    }\n", start);

        if (end < 0) {

            return code.substring(start);
        }
        return code.substring(start, end);
    }
}
