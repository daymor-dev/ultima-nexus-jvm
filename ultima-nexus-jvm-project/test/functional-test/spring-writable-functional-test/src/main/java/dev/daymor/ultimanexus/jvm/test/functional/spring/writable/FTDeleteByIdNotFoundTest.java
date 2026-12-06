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

/**
 * The {@code 404} a delete answers for an entity that does not exist.
 *
 * <p>
 * An entity whose writes are fulfilled by a side effect — a model, an HTTP service, a message producer — has no
 * store behind it, so its delete handler forwards the id without ever resolving it and cannot answer {@code 404}
 * for a missing entity. The generator therefore mixes this suite in only for an entity backed by a store.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTDeleteByIdNotFoundTest {
 *
 *     @Override
 *     public String getNonExistentIdPath() {
 *
 *         return "00000000-0000-0000-0000-000000000000";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTDeleteByIdTest
 * @since  0.9.0
 */
public interface FTDeleteByIdNotFoundTest extends FTDeleteByIdTest {

    @Test
    @DisplayName("Should return 404 when entity does not exist for delete")
    default void shouldReturn404WhenEntityDoesNotExistForDelete() {

        // Arrange
        final String idPath = getNonExistentIdPath();

        // Act / Assert
        requestClient().delete().uri(getBasePath() + "/" + idPath).exchange().expectStatus().isNotFound();
    }
}
