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

package dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.readable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.MvcControllerTestBase;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test interface for the
 * {@code GET /exists?filter=...} endpoint on a filtered MVC
 * controller.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @WebMvcTest(YourController.class)} to verify
 * that the controller correctly returns a JSON object whose
 * {@code exists} field is {@code true} when the count of rows
 * matching the supplied filter is non-zero, and {@code false}
 * otherwise. Provide a {@code @MockitoBean} for the input adapter
 * and stub responses as needed.
 * </p>
 *
 * <p>
 * The {@link #getValidFilterQuery()} hook supplies a URL-encoded
 * filter query string (e.g. {@code "name=eq:Acme"});
 * {@link #stubExistsByFilterTrue()} and
 * {@link #stubExistsByFilterFalse()} stub the input adapter for
 * the two outcomes.
 * </p>
 *
 * {@snippet :
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 * import org.springframework.test.context.bean.override.mockito.MockitoBean;
 * import org.springframework.test.web.servlet.MockMvc;
 *
 * @WebMvcTest(CompanyController.class)
 * class CompanyControllerIT implements MvcControllerExistsByFilterTest {
 *
 *     @Autowired
 *     private MockMvc mockMvc;
 *
 *     @MockitoBean
 *     private CompanyInputAdapter inputAdapter;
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
 *     public String getValidFilterQuery() {
 *
 *         return "name=eq:Acme";
 *     }
 *
 *     @Override
 *     public void stubExistsByFilterTrue() {
 *
 *         // stub inputAdapter so the count call returns a positive value
 *     }
 *
 *     @Override
 *     public void stubExistsByFilterFalse() {
 *
 *         // stub inputAdapter so the count call returns zero
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface MvcControllerExistsByFilterTest extends MvcControllerTestBase {

    /**
     * Path segment of the exists endpoint relative to
     * {@link #getBasePath()}.
     */
    String EXISTS_PATH = "/exists?";

    /**
     * JSON-path expression of the exists flag in the response.
     */
    String EXISTS_JSON_PATH = "$.exists";

    /**
     * Returns a valid URL-encoded filter query string for use in
     * the {@code GET /exists?filter=...} request.
     *
     * @return The filter query string (without the leading
     *         {@code ?}).
     */
    String getValidFilterQuery();

    /**
     * Stubs the input adapter so that an exists-by-filter call
     * against {@link #getValidFilterQuery()} reports a row
     * matching the filter.
     */
    void stubExistsByFilterTrue();

    /**
     * Stubs the input adapter so that an exists-by-filter call
     * against {@link #getValidFilterQuery()} reports no rows
     * matching the filter.
     */
    void stubExistsByFilterFalse();

    @Test
    @DisplayName("Should return 200 with exists=true when filter" + " matches")
    default void shouldReturn200WithExistsTrueWhenFilterMatches() throws Exception {

        // Arrange
        stubExistsByFilterTrue();

        // Act / Assert
        getMockMvc()
            .perform(get(getBasePath() + EXISTS_PATH + getValidFilterQuery()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath(EXISTS_JSON_PATH).value(true));
    }

    @Test
    @DisplayName("Should return 200 with exists=false when filter" + " matches none")
    default void shouldReturn200WithExistsFalseWhenFilterMatchesNone() throws Exception {

        // Arrange
        stubExistsByFilterFalse();

        // Act / Assert
        getMockMvc()
            .perform(get(getBasePath() + EXISTS_PATH + getValidFilterQuery()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath(EXISTS_JSON_PATH).value(false));
    }
}
