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

package dev.daymor.ultimanexus.jvm.test.functional.spring.conditional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/**
 * Functional test interface for RFC 7232 conditional-request
 * semantics on read endpoints.
 *
 * <p>
 * Provides the test that a read with {@code If-Match: "<stale>"} is ignored —
 * per RFC 7232 §3.1 {@code If-Match} is a precondition for unsafe methods, so a
 * safe {@code GET} returns {@code 200 OK} (the 412 precondition is enforced on
 * the write controllers instead). The validator-specific cases live in suites
 * the generator mixes in only for an entity that carries the validator:
 * {@link FTConditionalEtagTest} (versioned entity),
 * {@link FTConditionalEtagMutationTest} (versioned and not cached) and
 * {@link FTConditionalLastModifiedTest} (auditable entity).
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside other
 * read-side FT interfaces; the shared template methods from
 * {@link FTConditionalRequestTestBase} only need to be implemented
 * once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyConditionalFT implements FTConditionalRequestTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String createAndPersistEntityReturningIdPath() {
 *
 *         // persist a fresh Company and return its UUID
 *     }
 *
 *     @Override
 *     public void mutateAndPersistEntity(String idPath) {
 *
 *         // change a field and re-persist
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTConditionalRequestTestBase
 * @since  0.9.0
 */
public interface FTConditionalRequestTest extends FTConditionalRequestTestBase {

    /** Stale validator used by the {@code If-Match}-ignored-on-read test. */
    String STALE_ETAG = "\"00000000-stale\"";

    @Test
    @DisplayName("GET /{id} ignores If-Match on a safe read and returns 200")
    default void shouldIgnoreIfMatchOnRead() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .header(HttpHeaders.IF_MATCH, STALE_ETAG)
            .exchange()
            .expectStatus()
            .isOk();
    }
}
