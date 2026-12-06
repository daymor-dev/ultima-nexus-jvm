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

import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the soft delete {@link R2dbcOutputAdapterGenerator} emits for a soft-deleting reactive entity.
 *
 * <p>
 * Spring Data R2DBC has no soft delete, so a delete that is left as the plain {@code DELETE} silently removes a row
 * the entity declared recoverable. The cases below decide the replacement: the delete hides the row in one statement
 * and reports an absent one as not found, every read path is confined to the visible rows, and an entity that is
 * restorable also restores and lists its trash.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcSoftDeleteAdapterGeneratorTest {

    /** The visibility restriction every read is confined to. */
    private static final String VISIBLE = "R2dbcSoftDelete.visible()";

    /** The filter of the delete and restore, which count the rows they matched. */
    private static final String MATCHED = ".filter(rows -> rows > 0)";

    /** The class name token of the runtime helper. */
    private static final String HELPER = "R2dbcSoftDelete";

    /** The start of the conditional-writer construction. */
    private static final String WRITER = "new R2dbcConditionalWriter<>(template, AccountEntity.class, ";

    /** The by-id lookup restricted to visible rows. */
    private static final String VISIBLE_BY_ID = "Criteria.where(\"id\").is(id).and(" + VISIBLE + ")";

    /** The signature of the update implementation. */
    private static final String UPDATE_SIGNATURE = "updateById(final UUID id";

    /** The write through the conditional writer, scoped by the writer's standing criteria alone. */
    private static final String WRITER_UPDATE = "conditionalWriter.updateWithin(withId, Criteria.empty())";

    /** The signature of the owner reference loader. */
    private static final String OWNER_LOADER = "loadOwner(final List<AccountEntity> rows)";

    /** The statement-by-id criteria a soft delete or restore matches. */
    private static final String BY_ID = "Criteria.where(\"id\").is(id)";

    /** The soft delete call hiding the matched row. */
    private static final String MARK_DELETED = "softDelete.markDeleted(";

    /** The soft restore call showing the matched row. */
    private static final String RESTORE_CALL = "softDelete.restore(";

    /** The signature of the plain restore. */
    private static final String RESTORE_SIGNATURE = "restoreById(final UUID id)";

    /** The signature of the plain trash listing. */
    private static final String TRASH_SIGNATURE = "findAllDeleted()";

    /** The trash listing that is not narrowed by any owner. */
    private static final String UNSCOPED_TRASH = "softDelete.findDeleted(Criteria.empty())";

    /** A physical delete call. */
    private static final String DELETE_CALL = ".delete(";

    /** The assertion label of a lookup by id. */
    private static final String LOOKUP = "a lookup by id";

    /** The assertion label of an existence check. */
    private static final String EXISTENCE = "an existence check";

    /** The conjunction of two criteria. */
    private static final String AND = ".and(";

    /** The by-id criteria of an owned entity: the id and the owner criteria of the caller's scope. */
    private static final String OWNED_BY_ID
        = "Criteria.where(\"id\").is(id).and(ownership.scoped(\"Account\", \"ownerId\", \"\", scope))";

    /** The not-found signal of an operation that matched no row. */
    private static final String NOT_FOUND = "new NotFoundException(AccountEntity.class, id)";

    /** The restore port an adapter of a restorable entity fulfils. */
    private static final String RESTORE_PORT = "ReactiveOutputPortRestoreById<UUID>";

    /** The trash port an adapter of a restorable entity fulfils. */
    private static final String TRASH_PORT = "ReactiveOutputPortFindAllDeleted<UUID, AccountEntity>";

    @Test
    void shouldHideTheRowInsteadOfDeletingItWhenSoftDeleted() {

        final String delete = bodyOf(R2dbcAdapterFixtures.generateSoftDeleted(), "deleteById(final UUID id)");

        assertThat(delete).as("the delete marks the flag").contains(MARK_DELETED + BY_ID + ")");
        assertThat(delete).as("no row is removed").doesNotContain("template.delete(").doesNotContain(DELETE_CALL);
        assertThat(delete).as("a delete matching no visible row is not found, never a success")
            .contains(MATCHED)
            .contains(NOT_FOUND);
    }

    @Test
    void shouldKeepPlainDeleteWhenNotSoftDeleted() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).as("an entity that does not soft-delete is untouched")
            .contains("template.delete(AccountEntity.class)")
            .doesNotContain(HELPER)
            .doesNotContain("softDelete");
    }

    @Test
    void shouldConfineEveryReadPathToVisibleRowsWhenSoftDeleted() {

        final String code = R2dbcAdapterFixtures.generateSoftDeleted();

        assertThat(code).as("the page and count executor")
            .contains("new R2dbcQueryExecutor<>(template, AccountEntity.class, " + VISIBLE + ")");
        assertThat(code).as("the aggregate executor")
            .contains("new R2dbcAggregateExecutor<>(template, AccountEntity.class, " + VISIBLE + ")");
        assertThat(code).as("the conditional writer").contains(WRITER + VISIBLE + ")");
        assertThat(bodyOf(code, "findById(final UUID id)")).as(LOOKUP).contains(VISIBLE_BY_ID);
        assertThat(bodyOf(code, "existsById(final UUID id)")).as(EXISTENCE).contains(VISIBLE_BY_ID);
    }

    @Test
    void shouldWriteOnlyVisibleRowsWhenSoftDeletedEntityIsUpdated() {

        final String update = bodyOf(R2dbcAdapterFixtures.generateSoftDeleted(), UPDATE_SIGNATURE);

        // A plain template.update(entity) rewrites the row by id whatever its flag; the conditional writer puts
        // the visibility criteria in the UPDATE itself.
        assertThat(update).as("the update goes through the writer whose standing criteria hides the trash")
            .contains(WRITER_UPDATE)
            .doesNotContain("template.update(");
    }

    @Test
    void shouldWriteOnlyVisibleRowsWhenSoftDeletedEntityIsVersioned() {

        final String code = R2dbcAdapterFixtures.generateSoftDeletedVersioned();

        assertThat(bodyOf(code, UPDATE_SIGNATURE)).as("versioned and soft-deleting").contains(WRITER_UPDATE);
        assertThat(code).contains(WRITER + VISIBLE + ")");
    }

    @Test
    void shouldOnlyUseTheStandingCriteriaOfAnEntityThatSoftDeletes() {

        final String code = R2dbcAdapterFixtures.generateAggregated();

        assertThat(code).as("an entity that does not soft-delete keeps its executors unconfined")
            .contains("new R2dbcQueryExecutor<>(template, AccountEntity.class)")
            .contains("new R2dbcAggregateExecutor<>(template, AccountEntity.class)")
            .doesNotContain(VISIBLE);
    }

    @Test
    void shouldRestoreAndListTheTrashWhenRestorable() {

        final String code = R2dbcAdapterFixtures.generateRestorable();

        assertThat(code).as("the restore port").contains(RESTORE_PORT);
        assertThat(code).as("the trash port").contains(TRASH_PORT);
        assertThat(bodyOf(code, RESTORE_SIGNATURE)).as("restore matches only a deleted row")
            .contains(RESTORE_CALL + BY_ID + ")")
            .contains(MATCHED)
            .contains(NOT_FOUND);
        assertThat(bodyOf(code, TRASH_SIGNATURE)).as("the trash is streamed past the restriction")
            .contains(UNSCOPED_TRASH);
    }

    @Test
    void shouldNotRestoreWhenNotRestorable() {

        final String code = R2dbcAdapterFixtures.generateSoftDeleted();

        assertThat(code).as("a soft-deleting entity that is not restorable offers no way back")
            .doesNotContain("restoreById")
            .doesNotContain("findAllDeleted")
            .doesNotContain(RESTORE_PORT);
    }

    @Test
    void shouldHideSoftDeletedTargetsFromThePageReferences() {

        final String loader = bodyOf(R2dbcAdapterFixtures.generateReferencingSoftDeletedTarget(), OWNER_LOADER);

        assertThat(loader).as("a target the row points at but that was deleted is not attached")
            .contains("Criteria.where(\"id\").in(keys).and(" + VISIBLE + ")");
    }

    @Test
    void shouldLoadEveryTargetWhenTheTargetDoesNotSoftDelete() {

        final String loader = bodyOf(R2dbcAdapterFixtures.generateWithReference(), OWNER_LOADER);

        assertThat(loader).as("a plain target is read unrestricted")
            .contains("Criteria.where(\"id\").in(keys)")
            .doesNotContain(HELPER);
    }

    @Test
    void shouldHideOnlyTheCallersRowWhenAnOwnedEntityIsSoftDeleted() {

        final String delete = bodyOf(ownedCode(false), "deleteById(final OwnershipScope scope, final UUID id)");

        assertThat(delete).as("the flag is set in the one statement that also carries the owner criteria")
            .contains(MARK_DELETED + OWNED_BY_ID + ")")
            .doesNotContain(DELETE_CALL);
        assertThat(delete).as("a row of somebody else is not found, never a success")
            .contains(MATCHED)
            .contains(NOT_FOUND);
    }

    @Test
    void shouldNarrowTheLookupsOfAnOwnedSoftDeletingEntityToVisibleRows() {

        final String code = ownedCode(false);

        assertThat(bodyOf(code, "findById(final OwnershipScope scope, final UUID id)")).as(LOOKUP)
            .contains(OWNED_BY_ID + AND + VISIBLE + ")");
        assertThat(bodyOf(code, "existsById(final OwnershipScope scope, final UUID id)")).as(EXISTENCE)
            .contains(OWNED_BY_ID + AND + VISIBLE + ")");
    }

    @Test
    void shouldRestoreOnlyTheCallersRowWhenAnOwnedEntityIsRestorable() {

        final String code = ownedCode(true);

        assertThat(code).as("the scope-taking restore and trash ports")
            .contains("ReactiveOutputPortRestoreByIdOwned<UUID>")
            .contains("ReactiveOutputPortFindAllDeletedOwned<UUID, AccountEntity>");
        assertThat(bodyOf(code, "restoreById(final OwnershipScope scope, final UUID id)"))
            .as("the restore matches a deleted row of the caller's scope only")
            .contains(RESTORE_CALL + OWNED_BY_ID + ")")
            .contains(MATCHED)
            .contains(NOT_FOUND);
        assertThat(bodyOf(code, "findAllDeleted(final OwnershipScope scope)"))
            .as("the trash lists the caller's deleted rows only")
            .contains("softDelete.findDeleted(ownership.scoped(")
            .contains("scope)");
    }

    @Test
    void shouldNotOfferAnUnscopedRestoreOrTrashWhenAnOwnedEntityIsRestorable() {

        final String code = ownedCode(true);

        assertThat(code).as("no restore or trash method that skips the owner criteria")
            .doesNotContain(RESTORE_SIGNATURE)
            .doesNotContain(TRASH_SIGNATURE)
            .doesNotContain(UNSCOPED_TRASH);
    }

    private static String ownedCode(final boolean restorable) {

        return new R2dbcOutputAdapterGenerator(R2dbcAdapterFixtures.ownedSoftDeletedMetadata(restorable),
            R2dbcAdapterFixtures.PROCESSOR_NAME, true, true, false).generate()
            .stream()
            .map(Object::toString)
            .collect(Collectors.joining());
    }

    // Slices the generated source from a method signature to the blank line that ends its body, so an
    // assertion is about one method rather than the whole file.
    private static String bodyOf(final String code, final String signature) {

        final int start = code.indexOf(signature);

        assertThat(start).as("the generated source declares " + signature).isNotNegative();

        final int end = code.indexOf("\n\n", start);

        if (end < 0) {

            return code.substring(start);
        }

        return code.substring(start, end);
    }
}
