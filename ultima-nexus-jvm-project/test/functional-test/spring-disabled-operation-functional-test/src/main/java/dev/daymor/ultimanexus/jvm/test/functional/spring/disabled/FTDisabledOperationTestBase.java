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

import org.springframework.http.HttpMethod;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Base interface for functional tests of partial-CRUD
 * controllers.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods that point at
 * one HTTP verb the controller is expected to handle and one it
 * is expected to reject with {@code 405 Method Not Allowed}.
 * When a concrete test class implements multiple
 * disabled-operation FT interfaces, these methods only need to
 * be implemented once.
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
 *     public HttpMethod getEnabledOperationMethod() {
 *
 *         return HttpMethod.GET;
 *     }
 *
 *     @Override
 *     public String getEnabledOperationPath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public HttpMethod getDisabledOperationMethod() {
 *
 *         return HttpMethod.DELETE;
 *     }
 *
 *     @Override
 *     public String getDisabledOperationPath() {
 *
 *         return "/companies/00000000-0000-0000-0000-000000000000";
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
public interface FTDisabledOperationTestBase extends FTTestBase {

    /**
     * Returns the HTTP method of an operation the controller is
     * expected to handle.
     *
     * @return The enabled-operation HTTP method.
     */
    HttpMethod getEnabledOperationMethod();

    /**
     * Returns the path matching {@link #getEnabledOperationMethod()}.
     *
     * @return The path of the enabled operation.
     */
    String getEnabledOperationPath();

    /**
     * Returns the HTTP method of an operation excluded from
     * {@code @GenerateStack(operations = { ... })}.
     *
     * @return The disabled-operation HTTP method.
     */
    HttpMethod getDisabledOperationMethod();

    /**
     * Returns the path matching {@link #getDisabledOperationMethod()}.
     *
     * @return The path of the disabled operation.
     */
    String getDisabledOperationPath();
}
