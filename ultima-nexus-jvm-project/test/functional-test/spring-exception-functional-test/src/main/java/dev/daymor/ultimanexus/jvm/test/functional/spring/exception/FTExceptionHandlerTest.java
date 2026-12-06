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

package dev.daymor.ultimanexus.jvm.test.functional.spring.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for exception handling.
 *
 * <p>
 * Provides default tests that verify the global exception
 * handler correctly converts {@code NotFoundException} into an
 * RFC 9457 problem-detail response with the expected status and
 * title fields. Tests exercise the full HTTP stack with a real
 * database.
 * </p>
 *
 * <p>
 * Unlike the integration test counterpart, this interface does
 * not test {@code InvalidInputException} since functional tests
 * use a real database and triggering an invalid-input scenario
 * requires entity-specific knowledge.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFTExceptionHandler implements FTExceptionHandlerTest {
 *
 *     @Autowired
 *     private HttpTestClient client;
 *
 *     @Override
 *     public HttpTestClient getClient() {
 *
 *         return client;
 *     }
 *
 *     @Override
 *     public String getNotFoundRequestPath() {
 *
 *         return "/companies/" + "00000000-0000-0000-0000-000000000000";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface FTExceptionHandlerTest extends FTTestBase {

    /**
     * JSON path expression for the status field in a problem
     * detail.
     */
    String JSON_STATUS = "$.status";

    /**
     * JSON path expression for the title field in a problem
     * detail.
     */
    String JSON_TITLE = "$.title";

    /**
     * HTTP 404 Not Found status code.
     */
    int HTTP_NOT_FOUND = 404;

    /**
     * Returns the request path that triggers a not-found
     * scenario (e.g. a GET to a non-existent entity).
     *
     * @return A request path that results in a 404.
     */
    String getNotFoundRequestPath();

    @Test
    @DisplayName("Should return 404 with problem detail for" + " NotFoundException")
    default void shouldReturn404WithProblemDetailForNotFound() {

        // Act / Assert
        requestClient().get()
            .uri(getNotFoundRequestPath())
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectBody()
            .jsonPath(JSON_STATUS)
            .isEqualTo(HTTP_NOT_FOUND)
            .jsonPath(JSON_TITLE)
            .isEqualTo("not_found");
    }
}
