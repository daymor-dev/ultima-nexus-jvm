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
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerUpdateById;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test interface for {@link MvcControllerUpdateById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @WebMvcTest(YourController.class)} to verify
 * that your controller correctly handles full-update (PUT)
 * requests through the MVC layer. Provide a {@code @MockitoBean}
 * for the input adapter and stub responses as needed.
 * </p>
 *
 * <p>
 * This interface can be composed with other controller test
 * interfaces in a single test class. Shared template methods like
 * {@link #getMockMvc()}, {@link #getBasePath()},
 * {@link #getValidIdPath()}, and {@link #getValidInputJson()}
 * only need to be implemented once.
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
 * class CompanyControllerIT implements MvcControllerUpdateByIdTest {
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
 *     public void stubUpdateByIdSuccess(final String idPath) {
 *
 *         // stub inputAdapter.updateById(...)
 *     }
 *
 *     @Override
 *     public void stubUpdateByIdNotFound(final String idPath) {
 *
 *         // stub to throw NotFoundException
 *     }
 *
 *     @Override
 *     public String getValidIdPath() {
 *
 *         return UUID.randomUUID().toString();
 *     }
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"name\":\"Updated\"}";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MvcControllerUpdateById
 * @since  0.9.0
 */
public interface MvcControllerUpdateByIdTest extends MvcControllerWritableTestBase {

    /**
     * Stubs the input adapter so that an update-by-ID call with
     * the given {@code idPath} returns a successful response.
     *
     * @param idPath The ID path segment used in the request.
     */
    void stubUpdateByIdSuccess(String idPath);

    /**
     * Stubs the input adapter so that an update-by-ID call with
     * the given {@code idPath} throws a {@link NotFoundException}.
     *
     * @param idPath The ID path segment used in the request.
     */
    void stubUpdateByIdNotFound(String idPath);

    @Test
    @DisplayName("Should return 200 when update succeeds")
    default void shouldReturn200WhenUpdateSucceeds() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubUpdateByIdSuccess(idPath);

        // Act / Assert
        getMockMvc().perform(put(getBasePath() + "/" + idPath).contentType(MediaType.APPLICATION_JSON)
            .content(getValidInputJson())
            .accept(MediaType.APPLICATION_JSON)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should return 404 when entity does not exist" + " for update")
    default void shouldReturn404WhenEntityDoesNotExistForUpdate() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubUpdateByIdNotFound(idPath);

        // Act / Assert
        getMockMvc().perform(put(getBasePath() + "/" + idPath).contentType(MediaType.APPLICATION_JSON)
            .content(getValidInputJson())
            .accept(MediaType.APPLICATION_JSON)).andExpect(status().isNotFound());
    }
}
