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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveRestoreSurface}, the restore and trash endpoints of a soft-deleting reactive entity.
 *
 * <p>
 * The cases decide that the surface follows the entity's declaration: it exists exactly when the entity is
 * restorable and can be deleted, in the service and in the controller alike, so neither exposes an endpoint the
 * other cannot serve.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveRestoreSurfaceTest {

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Matches the line wrapping JavaPoet applies to a long signature. */
    private static final String WHITESPACE = "\\s+";

    /** The token every restore type and member carries. */
    private static final String RESTORE = "Restore";

    /** The token every trash type and member carries. */
    private static final String TRASH = "FindAllDeleted";

    /** The restore controller interface a restorable entity's controller implements. */
    private static final String RESTORE_CONTROLLER = "ReactiveControllerRestoreById<UUID>";

    /** The trash controller interface a restorable entity's controller implements. */
    private static final String TRASH_CONTROLLER
        = "ReactiveControllerFindAllDeleted<UUID, AccountEntity, AccountEntity>";

    /** The restore service interface a restorable entity's service implements. */
    private static final String RESTORE_SERVICE = "ReactiveServiceRestoreById<UUID>";

    /** The trash service interface a restorable entity's service implements. */
    private static final String TRASH_SERVICE = "ReactiveServiceFindAllDeleted<UUID, AccountEntity>";

    @Test
    void shouldServeRestoreAndTrashFromTheControllerWhenRestorable() {

        final String code = controller(R2dbcAdapterFixtures.softDeletedMetadata(true));

        assertThat(code).as("POST /{id}/restore").contains(RESTORE_CONTROLLER);
        assertThat(code).as("GET /deleted").contains(TRASH_CONTROLLER);
        assertThat(code).as("both delegate to the service")
            .contains("ReactiveInputPortRestoreById<UUID> getReactiveInputPortRestoreById(")
            .contains("ReactiveInputPortFindAllDeleted<UUID, AccountEntity> getReactiveInputPortFindAllDeleted(");
        assertThat(code).as("the trash is mapped to the wire like a page")
            .contains("Function<AccountEntity, AccountEntity> findAllDeletedResponseMapper(");
    }

    @Test
    void shouldImplementRestoreAndTrashInTheServiceWhenRestorable() {

        final String code = service(R2dbcAdapterFixtures.softDeletedMetadata(true));

        assertThat(code).as("the restore runs in a write transaction").contains(RESTORE_SERVICE);
        assertThat(code).as("the trash is a read").contains(TRASH_SERVICE);
        assertThat(code).as("both reach the adapter's ports")
            .contains("ReactiveOutputPortRestoreById<UUID> getReactiveOutputPortRestoreById(")
            .contains("ReactiveOutputPortFindAllDeleted<UUID, AccountEntity> getReactiveOutputPortFindAllDeleted(");
    }

    @Test
    void shouldServeNothingMoreThanDeleteWhenSoftDeletedButNotRestorable() {

        final EntityMetadata metadata = R2dbcAdapterFixtures.softDeletedMetadata(false);

        assertThat(controller(metadata)).as("a trash nobody can empty or restore is not exposed")
            .doesNotContain(RESTORE)
            .doesNotContain(TRASH);
        assertThat(service(metadata)).doesNotContain(RESTORE).doesNotContain(TRASH);
    }

    @Test
    void shouldServeNothingMoreThanDeleteWhenNotSoftDeleted() {

        final EntityMetadata metadata = R2dbcAdapterFixtures.plainMetadata();

        assertThat(controller(metadata)).doesNotContain(RESTORE).doesNotContain(TRASH);
        assertThat(service(metadata)).doesNotContain(RESTORE).doesNotContain(TRASH);
    }

    @Test
    void shouldServeScopeTakingRestoreAndTrashFromTheServiceWhenOwned() {

        final String code = service(R2dbcAdapterFixtures.ownedSoftDeletedMetadata(true));

        assertThat(code).as("the service narrows the restore and the trash to the caller")
            .contains("ReactiveServiceRestoreByIdOwned<UUID>")
            .contains("ReactiveServiceFindAllDeletedOwned<UUID, AccountEntity>");
        assertThat(code).as("both reach the adapter's scope-taking ports")
            .contains("ReactiveOutputPortRestoreByIdOwned<UUID> getReactiveOutputPortRestoreByIdOwned(")
            .contains(
                "ReactiveOutputPortFindAllDeletedOwned<UUID, AccountEntity> getReactiveOutputPortFindAllDeletedOwned(");
        assertThat(code).as("no unscoped restore or trash interface that would skip the owner")
            .doesNotContain(RESTORE_SERVICE)
            .doesNotContain(TRASH_SERVICE);
    }

    @Test
    void shouldServeRestoreAndTrashFromTheControllerWhenOwned() {

        final String code = controller(R2dbcAdapterFixtures.ownedSoftDeletedMetadata(true));

        assertThat(code).as("POST /{id}/restore and GET /deleted, resolving the caller's scope")
            .contains(RESTORE_CONTROLLER)
            .contains(TRASH_CONTROLLER)
            .contains("ReactiveOwnedController");
    }

    @Test
    void shouldServeNothingMoreThanDeleteWhenOwnedButNotRestorable() {

        final EntityMetadata metadata = R2dbcAdapterFixtures.ownedSoftDeletedMetadata(false);

        assertThat(controller(metadata)).doesNotContain(RESTORE).doesNotContain(TRASH);
        assertThat(service(metadata)).doesNotContain(RESTORE).doesNotContain(TRASH);
    }

    // Collapses the line wrapping JavaPoet applies to a long signature, so an assertion reads one declaration.
    private static String controller(final EntityMetadata metadata) {

        return new ReactiveControllerClassGenerator(metadata, PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate()
            .toString()
            .replaceAll(WHITESPACE, " ");
    }

    private static String service(final EntityMetadata metadata) {

        return new ReactiveServiceClassGenerator(metadata, PROCESSOR_NAME, true, false).generate()
            .toString()
            .replaceAll(WHITESPACE, " ");
    }
}
