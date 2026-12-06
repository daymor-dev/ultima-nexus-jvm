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
import org.springframework.http.MediaType;

/**
 * Functional test interface for save (POST) endpoints.
 *
 * <p>
 * Provides a default test that verifies the POST endpoint
 * returns 201 Created when a valid entity is submitted. Tests
 * exercise the full HTTP stack with a real database.
 * </p>
 *
 * <p>
 * This interface can be composed with other FT interfaces in a
 * single test class. Shared template methods like
 * {@link #requestClient()}, {@link #getBasePath()}, and
 * {@link #getValidInputJson()} only need to be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTSaveTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"name\":\"Acme\"}";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTWritableTestBase
 * @since  0.9.0
 */
public interface FTSaveTest extends FTWritableTestBase {

    @Test
    @DisplayName("Should return 201 when save succeeds")
    default void shouldReturn201WhenSaveSucceeds() {

        // Act / Assert
        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .isCreated();
    }
}
