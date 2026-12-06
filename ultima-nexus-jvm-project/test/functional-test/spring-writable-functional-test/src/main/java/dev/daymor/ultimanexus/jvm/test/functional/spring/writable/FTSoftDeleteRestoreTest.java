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

package dev.daymor.ultimanexus.jvm.test.functional.spring.writable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Verifies the soft-delete restore surface of an entity carrying
 * {@code @EntityConfig(softDelete = true)} plus
 * {@code @Persistence(restorable = true)}.
 *
 * <p>
 * The generator maps an explicit {@code deleted} column and emits a
 * {@code POST {basePath}/{id}/restore} endpoint. This suite creates a
 * resource, soft-deletes it (hidden from reads, {@code 404}), restores it
 * ({@code 204}) and confirms it is readable again ({@code 200}); a second test
 * confirms restoring a never-deleted resource is {@code 404}. The
 * marker-clearing update bypasses the always-on soft-delete restriction so the
 * row returns to the read surface.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class TicketFT implements FTSoftDeleteRestoreTest {
 *
 *     @Override
 *     public String createAndPersistEntityReturningIdPath() {
 *
 *         return persistTicket().getId().toString();
 *     }
 *
 *     // ... other template methods inherited from FTTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTSoftDeleteRestoreTest extends FTTestBase {

    /** The single-resource path template appended to the base path. */
    String BY_ID = "/{id}";

    /** The restore sub-resource path template appended to the base path. */
    String RESTORE = "/{id}/restore";

    /**
     * Persists an entity and returns its id path segment, so the suite can
     * delete, restore and read it back.
     *
     * @return the persisted entity's id path segment
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Asserts a soft-deleted resource is hidden from reads and returns to the
     * read surface after a restore.
     */
    @Test
    @DisplayName("A soft-deleted resource is hidden, then visible again after restore")
    default void shouldHideWhenSoftDeletedThenRevealWhenRestored() {

        final String idPath = createAndPersistEntityReturningIdPath();

        requestClient().delete().uri(getBasePath() + BY_ID, idPath).exchange().expectStatus().isNoContent();

        requestClient().get().uri(getBasePath() + BY_ID, idPath).exchange().expectStatus().isNotFound();

        requestClient().post().uri(getBasePath() + RESTORE, idPath).exchange().expectStatus().isNoContent();

        requestClient().get().uri(getBasePath() + BY_ID, idPath).exchange().expectStatus().isOk();
    }

    /**
     * Asserts restoring a resource that was never deleted is {@code 404}.
     */
    @Test
    @DisplayName("Restoring a never-deleted resource returns 404")
    default void shouldReturnNotFoundWhenRestoringNeverDeleted() {

        final String idPath = createAndPersistEntityReturningIdPath();

        requestClient().post().uri(getBasePath() + RESTORE, idPath).exchange().expectStatus().isNotFound();
    }
}
