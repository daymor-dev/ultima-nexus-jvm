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

package dev.daymor.ultimanexus.jvm.test.functional.spring.tenancy;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Verifies a {@code @TenantScoped} resource cannot be deleted from another
 * tenant.
 *
 * <p>
 * The suite seeds a resource under its own tenant and deletes its id as
 * {@link #otherTenant()}. The delete must answer {@code 404 Not Found}, and the
 * resource must still be readable by its own tenant afterwards.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class NoteFT implements FTTenantDeleteIsolationTest {
 *
 *     @Override
 *     public String createAndPersistEntityReturningIdPath() {
 *
 *         return noteRepository.save(NoteTestDataBuilder.aNote()).getId().toString();
 *     }
 *
 *     // ... other template methods inherited from FTTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTenantTestBase
 * @since  0.9.0
 */
public interface FTTenantDeleteIsolationTest extends FTTenantTestBase {

    /**
     * Persists a resource under the suite's own tenant and returns its id as a
     * path segment.
     *
     * @return the persisted resource's id
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Asserts another tenant cannot delete a resource by id, and the resource
     * survives for its own tenant.
     */
    @Test
    @DisplayName("A resource is not found for delete from another tenant")
    default void shouldReturn404WhenAnotherTenantDeletesResourceById() {

        // Arrange
        final String path = getBasePath() + "/" + createAndPersistEntityReturningIdPath();

        // Act
        final int outsider = requestClientAsTenant(otherTenant()).delete()
            .uri(path)
            .exchange()
            .returnResult(byte[].class)
            .getStatus()
            .value();
        final int owner = requestClient().get().uri(path).exchange().returnResult(byte[].class).getStatus().value();

        // Assert — refused as missing for the outsider, still there for its own tenant
        Assertions.assertTrue(outsider == HttpStatus.NOT_FOUND.value() && owner == HttpStatus.OK.value(),
            () -> "tenant isolation broke: another tenant got " + outsider + ", the owning tenant got " + owner);
    }
}
