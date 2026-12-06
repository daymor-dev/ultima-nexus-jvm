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

package dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.writable;

import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.MvcControllerTestBase;

/**
 * Base interface for writable MVC controller integration tests.
 *
 * <p>
 * Extends {@link MvcControllerTestBase} with template methods
 * specific to write operations, such as providing valid JSON
 * request bodies and a valid ID path segment for endpoints that
 * address a single resource. When a concrete test class implements
 * multiple writable controller test interfaces, these methods only
 * need to be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 * import org.springframework.test.web.servlet.MockMvc;
 *
 * @WebMvcTest(CompanyController.class)
 * class CompanyControllerIT implements MvcControllerSaveTest, MvcControllerUpdateByIdTest {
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
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"name\":\"Acme\"}";
 *     }
 *
 *     @Override
 *     public String getValidIdPath() {
 *
 *         return "00000000-0000-0000-0000-000000000001";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MvcControllerTestBase
 * @since  0.9.0
 */
public interface MvcControllerWritableTestBase extends MvcControllerTestBase {

    /**
     * Returns a valid JSON request body for write endpoints.
     *
     * @return A JSON string representing a valid input.
     */
    String getValidInputJson();

    /**
     * Returns a valid ID path segment for endpoints addressing a
     * single resource by identifier.
     *
     * @return A valid ID as a String path segment.
     */
    String getValidIdPath();
}
