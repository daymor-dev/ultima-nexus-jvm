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

package dev.daymor.ultimanexus.jvm.test.functional.spring.disabled;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Functional test interface for partial-CRUD controllers.
 *
 * <p>
 * Provides default tests covering two outcomes of a
 * {@code @GenerateStack(operations = { ... })} configuration that
 * excludes one or more operations: the disabled operation's HTTP
 * verb returns {@code 405 Method Not Allowed}, while the enabled
 * operation continues to return a 2xx response.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 * import org.springframework.http.HttpMethod;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFT implements FTDisabledOperationTest {
 *
 *     @Override
 *     public HttpMethod getDisabledOperationMethod() {
 *
 *         return HttpMethod.DELETE;
 *     }
 *
 *     // ... other template methods inherited from FTDisabledOperationTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTDisabledOperationTestBase
 * @since  0.9.0
 */
public interface FTDisabledOperationTest extends FTDisabledOperationTestBase {

    @Test
    @DisplayName("A disabled operation returns 405 Method Not Allowed")
    default void shouldReturn405WhenOperationDisabled() {

        // Act / Assert
        requestClient().method(getDisabledOperationMethod())
            .uri(getDisabledOperationPath())
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }

    @Test
    @DisplayName("An enabled operation returns a 2xx response")
    default void shouldAllowEnabledOperation() {

        // Act / Assert
        requestClient().method(getEnabledOperationMethod())
            .uri(getEnabledOperationPath())
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }
}
