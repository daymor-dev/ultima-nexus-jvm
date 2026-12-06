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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerDeleteById;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test interface for {@link MvcControllerDeleteById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @WebMvcTest(YourController.class)} to verify
 * that your controller correctly handles delete (DELETE) requests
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
 * class CompanyControllerIT implements MvcControllerDeleteByIdTest {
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
 *     public void stubDeleteByIdSuccess(final String idPath) {
 *
 *         // stub inputAdapter.deleteById(...)
 *     }
 *
 *     @Override
 *     public void stubDeleteByIdNotFound(final String idPath) {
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
 * @see    MvcControllerDeleteById
 * @since  0.9.0
 */
public interface MvcControllerDeleteByIdTest extends MvcControllerWritableTestBase {

    /**
     * Stubs the input adapter so that a delete-by-ID call with the
     * given {@code idPath} returns a successful 204 response.
     *
     * @param idPath The ID path segment used in the request.
     */
    void stubDeleteByIdSuccess(String idPath);

    /**
     * Stubs the input adapter so that a delete-by-ID call with the
     * given {@code idPath} throws a {@link NotFoundException}.
     *
     * @param idPath The ID path segment used in the request.
     */
    void stubDeleteByIdNotFound(String idPath);

    @Test
    @DisplayName("Should return 204 when delete succeeds")
    default void shouldReturn204WhenDeleteSucceeds() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubDeleteByIdSuccess(idPath);

        // Act / Assert
        getMockMvc().perform(delete(getBasePath() + "/" + idPath).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Should return 404 when entity does not exist" + " for delete")
    default void shouldReturn404WhenEntityDoesNotExistForDelete() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubDeleteByIdNotFound(idPath);

        // Act / Assert
        getMockMvc().perform(delete(getBasePath() + "/" + idPath).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound());
    }
}
