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

/**
 * Functional test interface for HAL link shape on read endpoints.
 *
 * <p>
 * Provides default tests that verify HAL-shaped responses carry
 * the expected {@code _links} block. Coverage includes the
 * mandatory {@code self} rel. The {@code edit} rel is
 * {@link FTHateoasEditLinkTest} and the {@code _embedded} collection
 * block is {@link FTHateoasEmbeddedTest}.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside other
 * FT interfaces — the shared template methods from
 * {@link FTHateoasTestBase} need only be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFT implements FTHateoasLinksTest {
 *
 *     @Override
 *     public String createAndPersistEntityReturningIdPath() {
 *
 *         return persistCompany().getId().toString();
 *     }
 *
 *     // ... other template methods inherited from FTTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTHateoasTestBase
 * @since  0.9.0
 */
public interface FTHateoasLinksTest extends FTHateoasTestBase {

    /** JSON path for the mandatory {@code self} link href. */
    String JSON_LINKS_SELF_HREF = "$._links.self.href";

    @Test
    @DisplayName("Single-resource GET response includes _links.self.href")
    default void shouldIncludeSelfLinkInSingleResourceResponse() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_LINKS_SELF_HREF)
            .exists();
    }
}
