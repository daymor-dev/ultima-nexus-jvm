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
 * Unit tests for the soft delete {@link JdbcOutputAdapterGenerator} emits for a soft-deleting entity.
 *
 * <p>
 * Spring Data JDBC has no soft delete, so a delete that is left as the plain {@code DELETE} silently removes a row the
 * entity declared recoverable. The cases below decide the replacement: the delete flags the row, every read path is
 * confined to the visible rows, a write cannot reach a hidden row, and an entity that is restorable also restores and
 * lists its trash.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcSoftDeleteAdapterGeneratorTest {

    /** The signature of the lookup by id. */
    private static final String FIND_BY_ID = "findById(final UUID id)";

    /** The signature of the update implementation. */
    private static final String UPDATE_SIGNATURE = "public AccountEntity updateById(final UUID id";

    /** The bare template update that would write over a hidden row. */
    private static final String TEMPLATE_UPDATE = "template.update(";

    /** The signature of the snapshot loader the restore evaluates its precondition through. */
    private static final String SNAPSHOT_SIGNATURE = "loadVersionSnapshotIncludingDeleted(final UUID id)";

    /** The class name token of the runtime helper. */
    private static final String HELPER = "JdbcSoftDelete";

    /** The visibility restriction every read is confined to. */
    private static final String VISIBLE = "JdbcSoftDelete.visible()";

    /** The signature of the load of the freshness coordinates a conditional write evaluates against. */
    private static final String LOAD_SNAPSHOT = "public Optional<VersionSnapshot> loadVersionSnapshot(";

    /** The port a versioned entity's adapter fulfils so the service can evaluate a precondition. */
    private static final String SNAPSHOT_PORT = "OutputPortLoadVersionSnapshot<UUID>";

    /** The signature of the delete implementation. */
    private static final String DELETE_SIGNATURE = "public void deleteById(final UUID id)";

    /** The write through the conditional writer, whose locking read leaves the trash unmatched. */
    private static final String WRITER_UPDATE = "conditionalWriter.replace(entity)";

    /** The restore port an adapter of a restorable entity fulfils. */
    private static final String RESTORE_PORT = "OutputPortRestoreById<UUID>";

    /** The trash port an adapter of a restorable entity fulfils. */
    private static final String TRASH_PORT = "OutputPortFindAllDeleted<UUID, AccountEntity>";

    @Test
    void shouldFlagTheRowInsteadOfDeletingItWhenSoftDeleted() {

        final String delete
            = bodyOf(generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, false)), DELETE_SIGNATURE);

        assertThat(delete).as("the delete flags the row").contains("softDelete.markDeleted(id);");
        assertThat(delete).as("no row is removed").doesNotContain("template.deleteById").doesNotContain("delete(");
    }

    @Test
    void shouldKeepPlainDeleteWhenNotSoftDeleted() {

        final String code = generate(SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JDBC));

        assertThat(code).as("an entity that does not soft-delete is untouched")
            .contains("template.deleteById(id, AccountEntity.class)")
            .doesNotContain(HELPER)
            .doesNotContain("softDelete");
    }

    @Test
    void shouldConfineEveryReadPathToVisibleRowsWhenSoftDeleted() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, false));

        assertThat(code).as("the page and count executor").contains("AccountEntity.class, " + VISIBLE + ")");
        assertThat(code).as("the aggregate executor")
            .contains("JdbcAggregateExecutor.confinedToVisible(jdbcOperations");
        assertThat(code).as("the conditional writer")
            .contains("JdbcConditionalWriter.confinedToVisible(template, jdbcOperations, AccountEntity.class)");
        assertThat(bodyOf(code, FIND_BY_ID)).as("a lookup by id").contains("softDelete.findVisible(id)");
        assertThat(bodyOf(code, "existsById(final UUID id)")).as("an existence check")
            .contains("softDelete.existsVisible(id)");
    }

    @Test
    void shouldLeaveExecutorsUnconfinedWhenNotSoftDeleted() {

        final String code = generate(SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JDBC));

        assertThat(code).as("an entity that does not soft-delete keeps its executors unconfined")
            .contains("new JdbcAggregateExecutor(jdbcOperations")
            .contains("new JdbcConditionalWriter<>(template, jdbcOperations, AccountEntity.class)")
            .doesNotContain(VISIBLE)
            .doesNotContain("confinedToVisible");
        assertThat(bodyOf(code, FIND_BY_ID)).contains("template.findById(id, AccountEntity.class)");
    }

    @Test
    void shouldWriteOnlyVisibleRowsWhenSoftDeletedEntityIsUpdated() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, false));
        final String update = bodyOf(code, UPDATE_SIGNATURE);

        // A plain template.update(entity) rewrites the row by id whatever its flag; the conditional writer's
        // locking read leaves the trash unmatched.
        assertThat(update).as("the update goes through the writer that hides the trash")
            .contains(WRITER_UPDATE)
            .contains("new NotFoundException(AccountEntity.class, id)")
            .doesNotContain(TEMPLATE_UPDATE);
    }

    @Test
    void shouldNotReachHiddenRowWhenSoftDeletedEntityIsSaved() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, false));
        final String save = bodyOf(code, "public AccountEntity save(final AccountEntity model)");

        assertThat(save).as("the replacement is the writer's, never a bare template update")
            .contains(WRITER_UPDATE)
            .doesNotContain(TEMPLATE_UPDATE);
        assertThat(save).as("a hidden row is reported as absent rather than inserted over")
            .contains("template.existsById(newId, AccountEntity.class)")
            .contains("throw new NotFoundException(AccountEntity.class, newId)");
    }

    @Test
    void shouldWriteThroughTheWriterEvenWhenOnlySavingWithoutUpdate() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeletingVersioned(OutputAdapterKind.JDBC, false));

        // A versioned entity's replacement is the variant that reports the version; the plain update delegates to it.
        assertThat(bodyOf(code, "public VersionedResult<AccountEntity> updateByIdVersioned(final UUID id"))
            .contains(WRITER_UPDATE);
        assertThat(bodyOf(code, UPDATE_SIGNATURE)).contains("return updateByIdVersioned(id, model).body();");
        assertThat(code).contains("JdbcConditionalWriter.confinedToVisible(");
    }

    @Test
    void shouldLoadVersionSnapshotOfVisibleRowsWhenSoftDeletedEntityIsVersioned() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.softDeletingVersioned(OutputAdapterKind.JDBC, false);
        final String snapshot = bodyOf(generate(metadata), LOAD_SNAPSHOT);

        assertThat(generatePort(metadata)).as("the service reaches the freshness coordinates through the port")
            .contains(SNAPSHOT_PORT);
        assertThat(snapshot).as("a hidden row has no coordinates to precondition against")
            .contains("softDelete.findVisible(id).map(entity -> new VersionSnapshot(entity.getVersion(), null))");
    }

    @Test
    void shouldLoadVersionSnapshotWhenAnEntityThatDoesNotSoftDeleteIsVersioned() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.versioned(OutputAdapterKind.JDBC);
        final String snapshot = bodyOf(generate(metadata), LOAD_SNAPSHOT);

        assertThat(generatePort(metadata)).contains(SNAPSHOT_PORT);
        assertThat(snapshot).contains("Optional.ofNullable(template.findById(id, AccountEntity.class))")
            .contains("new VersionSnapshot(entity.getVersion(), null)");
    }

    @Test
    void shouldOfferNoVersionSnapshotWhenTheEntityIsNotVersioned() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, true);

        assertThat(generatePort(metadata)).doesNotContain("OutputPortLoadVersionSnapshot");
        assertThat(generate(metadata)).doesNotContain("loadVersionSnapshot(");
    }

    @Test
    void shouldRestoreAndListTheTrashWhenRestorable() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, true);
        final String code = generate(metadata);

        assertThat(generatePort(metadata)).as("the restore port").contains(RESTORE_PORT);
        assertThat(generatePort(metadata)).as("the trash port").contains(TRASH_PORT);
        assertThat(bodyOf(code, "public void restoreById(final UUID id)")).as("restore matches only a deleted row")
            .contains("softDelete.restore(id);");
        assertThat(bodyOf(code, "public List<AccountEntity> findAllDeleted()"))
            .as("the trash is listed past the restriction")
            .contains("return softDelete.findDeleted();");
        assertThat(bodyOf(code, SNAPSHOT_SIGNATURE))
            .as("a live row has no snapshot to restore from, so restoring it is not found")
            .contains("softDelete.findDeleted(id).map(entity -> new VersionSnapshot(null, null))");
    }

    @Test
    void shouldDeclareTheSnapshotLoaderOnTheComposedPortWhenRestorable() {

        final String port = generatePort(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, true));

        assertThat(port).as("the service reaches the loader through the injected interface")
            .contains("Optional<VersionSnapshot> loadVersionSnapshotIncludingDeleted(final UUID id);");
    }

    @Test
    void shouldCarryTheVersionInTheSnapshotWhenTheRestorableEntityIsVersioned() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeletingVersioned(OutputAdapterKind.JDBC, true));

        assertThat(bodyOf(code, SNAPSHOT_SIGNATURE)).contains("entity.getVersion()");
    }

    @Test
    void shouldMapTheTrashToTheDomainModelWhenTheEntityIsMapped() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.softDeletingMapped(OutputAdapterKind.JDBC, true);

        assertThat(bodyOf(generate(metadata), "public List<Account> findAllDeleted()"))
            .contains("softDelete.findDeleted().stream().map(entityMapper::toDomain).toList()");
        assertThat(generatePort(metadata)).contains("OutputPortFindAllDeleted<UUID, Account>");
    }

    @Test
    void shouldNotRestoreWhenNotRestorable() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, false));

        assertThat(code).as("a soft-deleting entity that is not restorable offers no way back")
            .doesNotContain("restoreById")
            .doesNotContain("findAllDeleted");
        assertThat(generatePort(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, false)))
            .doesNotContain(RESTORE_PORT)
            .doesNotContain("loadVersionSnapshotIncludingDeleted");
    }

    @Test
    void shouldEmitNoSoftDeleteForAnOwnedEntityWhichThePreconditionRefuses() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeletingOwned(OutputAdapterKind.JDBC));

        // FlagSoftDeletePrecondition fails the compilation with its diagnostic; the generator must not add a
        // processor stack trace to it, and must not half-apply a soft delete that the owned ports cannot narrow.
        assertThat(code).as("generation completes, without the soft-delete helper").doesNotContain(HELPER);
    }

    private static String generate(final EntityMetadata metadata) {

        return generateFiles(metadata)[1];
    }

    private static String generatePort(final EntityMetadata metadata) {

        return generateFiles(metadata)[0];
    }

    private static String[] generateFiles(final EntityMetadata metadata) {

        return new JdbcOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled()).generate().stream().map(JavaFile::toString).toArray(String[]::new);
    }

    // Slices the generated source from a method signature to the blank line that ends its body, so an assertion is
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
