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

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable.MvcControllerFindById;
import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.MvcControllerTestBase;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test interface for {@link MvcControllerFindById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @WebMvcTest(YourController.class)} to verify
 * that your controller correctly handles find-by-ID requests
 * through the MVC layer. Provide a {@code @MockitoBean} for the
 * input adapter and stub responses as needed.
 * </p>
 *
 * <p>
 * This interface can be composed with other controller test
 * interfaces in a single test class. Shared template methods like
 * {@link #getMockMvc()}, {@link #getBasePath()}, and
 * {@link #getValidIdPath()} only need to be implemented once.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 * import org.springframework.test.context.bean.override.mockito.MockitoBean;
 * import org.springframework.test.web.servlet.MockMvc;
 *
 * @WebMvcTest(CompanyController.class)
 * class CompanyControllerIT implements MvcControllerFindByIdTest {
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
 *     public void stubFindByIdSuccess(final String idPath) {
 *
 *         // stub inputAdapter.findById(...)
 *     }
 *
 *     @Override
 *     public void stubFindByIdNotFound(final String idPath) {
 *
 *         // stub to throw NotFoundException
 *     }
 *
 *     @Override
 *     public String getValidIdPath() {
 *
 *         return UUID.randomUUID().toString();
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MvcControllerFindById
 * @since  0.9.0
 */
public interface MvcControllerFindByIdTest extends MvcControllerTestBase {

    /**
     * Stubs the input adapter so that a find-by-ID call with the
     * given {@code idPath} returns a successful response.
     *
     * @param idPath The ID path segment used in the request.
     */
    void stubFindByIdSuccess(String idPath);

    /**
     * Stubs the input adapter so that a find-by-ID call with the
     * given {@code idPath} throws a {@link NotFoundException}.
     *
     * @param idPath The ID path segment used in the request.
     */
    void stubFindByIdNotFound(String idPath);

    /**
     * Returns a valid ID path segment for use in requests.
     *
     * @return A valid ID as a String path segment.
     */
    String getValidIdPath();

    @Test
    @DisplayName("Should return 200 when entity is found")
    default void shouldReturn200WhenEntityIsFound() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubFindByIdSuccess(idPath);

        // Act / Assert
        getMockMvc().perform(get(getBasePath() + "/" + idPath).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should return 404 when entity is not found")
    default void shouldReturn404WhenEntityIsNotFound() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubFindByIdNotFound(idPath);

        // Act / Assert
        getMockMvc().perform(get(getBasePath() + "/" + idPath).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound());
    }
}
