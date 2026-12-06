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

package dev.daymor.ultimanexus.jvm.test.functional.spring.hateoas;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient.BodyContentSpec;

/**
 * The IANA {@code edit} link of a single-resource HAL body.
 *
 * <p>
 * The link is offered when the resource exposes a write surface the calling user may use, and not otherwise: a
 * read-only resource, or one whose writes are restricted to a role the caller does not hold, carries only
 * {@code self}. The generator mixes this suite in for every HAL entity and tells it, through
 * {@link #isWritable()}, which of the two the entity's declaration produces, so the test asserts the right
 * property in both cases.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTHateoasEditLinkTest {
 *
 *     @Override
 *     public boolean isWritable() {
 *
 *         return true;
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTHateoasLinksTest
 * @since  0.9.0
 */
public interface FTHateoasEditLinkTest extends FTHateoasTestBase {

    /** JSON path for the {@code edit} link href. */
    String JSON_LINKS_EDIT_HREF = "$._links.edit.href";

    /**
     * Returns whether the single-resource HAL body carries the {@code edit} link for the caller the suite runs as.
     *
     * @return {@code true} when the resource is writable by that caller, {@code false} for a read-only resource
     *         or one whose writes the caller may not make.
     */
    boolean isWritable();

    @Test
    @DisplayName("Single-resource GET response carries _links.edit.href exactly when the caller may write")
    default void shouldOfferEditLinkOnlyWhenTheCallerMayWrite() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act
        final BodyContentSpec body
            = requestClient().get().uri(getBasePath() + "/" + idPath).exchange().expectStatus().isOk().expectBody();

        // Assert
        if (isWritable()) {

            body.jsonPath(JSON_LINKS_EDIT_HREF).exists();
        } else {

            body.jsonPath(JSON_LINKS_EDIT_HREF).doesNotExist();
        }
    }
}
