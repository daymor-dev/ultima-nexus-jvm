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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test interface for the {@code GET /count?filter=...}
 * endpoint on a filtered MVC controller.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @WebMvcTest(YourController.class)} to verify
 * that the controller correctly returns a JSON object whose
 * {@code count} field reflects the number of rows matching the
 * supplied filter. Provide a {@code @MockitoBean} for the input
 * adapter and stub responses as needed.
 * </p>
 *
 * <p>
 * The {@link #getValidFilterQuery()} hook supplies a URL-encoded
 * filter query string (e.g. {@code "name=eq:Acme"}); the
 * {@link #stubCountSuccess(long)} hook stubs the input adapter to
 * return the given count for that filter. Multiple controller test
 * interfaces can be composed in a single test class via the
 * shared {@link MvcControllerTestBase} hierarchy.
 * </p>
 *
 * {@snippet :
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 * import org.springframework.test.context.bean.override.mockito.MockitoBean;
 * import org.springframework.test.web.servlet.MockMvc;
 *
 * @WebMvcTest(CompanyController.class)
 * class CompanyControllerIT implements MvcControllerCountTest {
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
 *     public void stubCountSuccess(final long count) {
 *
 *         // stub inputAdapter.count(filter) to return the given count
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface MvcControllerCountTest extends MvcControllerTestBase {

    /**
     * The arbitrary positive value returned by the stub for the
     * happy-path assertion. Exposed as a constant so it appears
     * exactly once in the JSON-path expectation and the stubbing
     * call.
     */
    long EXPECTED_POSITIVE_COUNT = 7L;

    /**
     * Path segment of the count endpoint relative to
     * {@link #getBasePath()}.
     */
    String COUNT_PATH = "/count?";

    /**
     * JSON-path expression of the count field in the response.
     */
    String COUNT_JSON_PATH = "$.count";

    /**
     * Returns a valid URL-encoded filter query string for use in
     * the {@code GET /count?filter=...} request.
     *
     * @return The filter query string (without the leading
     *         {@code ?}).
     */
    String getValidFilterQuery();

    /**
     * Stubs the input adapter so that a count call against the
     * filter from {@link #getValidFilterQuery()} returns the given
     * value.
     *
     * @param count The count value the stub returns.
     */
    void stubCountSuccess(long count);

    @Test
    @DisplayName("Should return 200 with positive count when filter" + " matches rows")
    default void shouldReturn200WithPositiveCountWhenFilterMatchesRows() throws Exception {

        // Arrange
        stubCountSuccess(EXPECTED_POSITIVE_COUNT);

        // Act / Assert
        getMockMvc().perform(get(getBasePath() + COUNT_PATH + getValidFilterQuery()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath(COUNT_JSON_PATH).value(EXPECTED_POSITIVE_COUNT));
    }

    @Test
    @DisplayName("Should return 200 with zero count when filter" + " matches none")
    default void shouldReturn200WithZeroCountWhenFilterMatchesNone() throws Exception {

        // Arrange
        stubCountSuccess(0L);

        // Act / Assert
        getMockMvc().perform(get(getBasePath() + COUNT_PATH + getValidFilterQuery()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath(COUNT_JSON_PATH).value(0));
    }
}
