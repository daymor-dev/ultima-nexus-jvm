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

package dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc;

import org.springframework.test.web.servlet.MockMvc;

/**
 * Base interface for MVC controller integration tests.
 *
 * <p>
 * Centralizes the shared template methods that all MVC controller
 * test interfaces require: the {@link MockMvc} instance and the
 * controller's base path. When a concrete test class implements
 * multiple controller test interfaces, these methods only need to
 * be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 * import org.springframework.test.web.servlet.MockMvc;
 *
 * @WebMvcTest(CompanyController.class)
 * class CompanyControllerIT implements MvcControllerFindByIdTest, MvcControllerExistsByIdTest {
 *
 *     @Autowired
 *     private MockMvc mockMvc;
 *
 *     @Override
 *     public MockMvc getMockMvc() {
 *
 *         return mockMvc;
 *     }
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface MvcControllerTestBase {

    /**
     * Returns the {@link MockMvc} instance for performing requests.
     *
     * @return The MockMvc instance.
     */
    MockMvc getMockMvc();

    /**
     * Returns the base path of the controller (e.g. "/companies").
     *
     * @return The base path.
     */
    String getBasePath();
}
