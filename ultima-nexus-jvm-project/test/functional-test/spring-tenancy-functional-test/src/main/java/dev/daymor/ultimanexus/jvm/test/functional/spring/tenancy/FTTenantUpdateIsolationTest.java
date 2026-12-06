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
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.writable.FTWritableTestBase;

/**
 * Verifies a {@code @TenantScoped} resource cannot be replaced from another
 * tenant.
 *
 * <p>
 * The suite seeds a resource under its own tenant and sends a full update for
 * its id as {@link #otherTenant()}. The update must answer {@code 404 Not
 * Found}, neither replacing the resource nor creating one under the other
 * tenant with the same id, and the resource must still be readable by its own
 * tenant afterwards.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class NoteFT implements FTTenantUpdateIsolationTest {
 *
 *     @Override
 *     public String getValidUpdateInputJson(final String idPath) {
 *
 *         return "{\"id\":\"" + idPath + "\",\"text\":\"rewritten\"}";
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
public interface FTTenantUpdateIsolationTest extends FTWritableTestBase, FTTenantTestBase {

    /**
     * Persists a resource under the suite's own tenant and returns its id as a
     * path segment.
     *
     * @return the persisted resource's id
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns a valid full-update body for the resource with the given id.
     *
     * @param  idPath the resource's id as a path segment
     * @return        the update body
     */
    String getValidUpdateInputJson(String idPath);

    /**
     * Asserts another tenant cannot update a resource by id, and the resource
     * survives for its own tenant.
     */
    @Test
    @DisplayName("A resource is not found for update from another tenant")
    default void shouldReturn404WhenAnotherTenantUpdatesResourceById() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();
        final String path = getBasePath() + "/" + idPath;

        // Act
        final int outsider = requestClientAsTenant(otherTenant()).put()
            .uri(path)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidUpdateInputJson(idPath))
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
