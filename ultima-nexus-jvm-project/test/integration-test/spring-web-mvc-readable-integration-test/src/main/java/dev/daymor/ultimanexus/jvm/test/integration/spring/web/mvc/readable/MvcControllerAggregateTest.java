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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test interface for the
 * {@code GET /aggregate?aggregate=...&groupBy=...} endpoint on a
 * filtered MVC controller.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @WebMvcTest(YourController.class)} to verify
 * that the controller correctly returns a JSON array whose
 * elements carry the requested aggregate functions (sum, avg, min,
 * max, count) computed over the rows matching the supplied filter
 * and grouped by the supplied group-by expression. Provide a
 * {@code @MockitoBean} for the input adapter and stub responses
 * as needed.
 * </p>
 *
 * <p>
 * The {@link #getValidAggregateQuery()} hook supplies a complete
 * URL-encoded query string carrying the {@code aggregate=...}
 * projections and, optionally, {@code groupBy=...} paths and typed filter
 * parameters; the
 * {@link #stubAggregateSuccess()} hook stubs the input adapter to
 * return a representative result for that query.
 * </p>
 *
 * {@snippet :
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 * import org.springframework.test.context.bean.override.mockito.MockitoBean;
 * import org.springframework.test.web.servlet.MockMvc;
 *
 * @WebMvcTest(CompanyController.class)
 * class CompanyControllerIT implements MvcControllerAggregateTest {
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
 *     public String getValidAggregateQuery() {
 *
 *         return "aggregate=total:revenue.sum()&groupBy=status&country=FR";
 *     }
 *
 *     @Override
 *     public void stubAggregateSuccess() {
 *
 *         ResponseEntity<?> rows = ResponseEntity.ok(List.of(Map.of("total", 1000)));
 *
 *         willReturn(rows).given(inputAdapter).aggregateFiltered(any(CompanyAggregateRequest.class), any());
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface MvcControllerAggregateTest extends MvcControllerTestBase {

    /**
     * Returns a valid URL-encoded query string carrying the aggregate
     * projections (and any group-by paths or filter parameters) expected by
     * the controller.
     *
     * @return The combined query string (without the leading
     *         {@code ?}).
     */
    String getValidAggregateQuery();

    /**
     * Stubs the input adapter so that an aggregate call against
     * the query from {@link #getValidAggregateQuery()} returns a
     * representative non-empty result. The actual contents are not
     * asserted by the default test, only that the response has
     * status 200 and a JSON content type.
     */
    void stubAggregateSuccess();

    @Test
    @DisplayName("Should return 200 JSON when aggregate query is" + " valid")
    default void shouldReturn200JsonWhenAggregateQueryIsValid() throws Exception {

        // Arrange
        stubAggregateSuccess();

        // Act / Assert
        getMockMvc()
            .perform(get(getBasePath() + "/aggregate?" + getValidAggregateQuery()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }
}
