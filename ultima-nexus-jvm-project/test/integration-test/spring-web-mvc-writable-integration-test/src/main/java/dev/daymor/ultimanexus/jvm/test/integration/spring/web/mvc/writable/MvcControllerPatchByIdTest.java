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

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerPatchByIdMultiStrategy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test interface for
 * {@link MvcControllerPatchByIdMultiStrategy} implementations.
 *
 * <p>
 * Verifies that the controller's {@code PATCH /{id}} endpoint
 * correctly negotiates between the three patch content types the
 * framework supports:
 * </p>
 * <ul>
 * <li>{@code application/json-patch+json} (RFC 6902 — an array
 * of {@code op}/{@code path}/{@code value} operations)</li>
 * <li>{@code application/merge-patch+json} (RFC 7396 — a sparse
 * JSON object whose null fields clear columns)</li>
 * <li>{@code application/json} (deep-merge — a sparse JSON
 * object whose null fields are ignored)</li>
 * </ul>
 *
 * <p>
 * Implement this interface in your test class and annotate with
 * {@code @WebMvcTest(YourController.class)}. The implementer
 * supplies one valid request body per content type and a stub
 * that lets the patch reach the controller's input adapter
 * successfully.
 * </p>
 *
 * {@snippet :
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 * import org.springframework.test.context.bean.override.mockito.MockitoBean;
 * import org.springframework.test.web.servlet.MockMvc;
 *
 * @WebMvcTest(CompanyController.class)
 * class CompanyControllerIT implements MvcControllerPatchByIdTest {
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
 *     public String getValidIdPath() {
 *
 *         return "00000000-0000-0000-0000-000000000001";
 *     }
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"name\":\"Renamed\"}";
 *     }
 *
 *     @Override
 *     public String getValidJsonPatchBody() {
 *
 *         return "[{\"op\":\"replace\",\"path\":\"/name\",\"value\":\"Renamed\"}]";
 *     }
 *
 *     @Override
 *     public String getValidMergePatchBody() {
 *
 *         return "{\"name\":\"Renamed\"}";
 *     }
 *
 *     @Override
 *     public String getValidDeepMergeBody() {
 *
 *         return "{\"name\":\"Renamed\"}";
 *     }
 *
 *     @Override
 *     public void stubPatchByIdSuccess(final String idPath) {
 *
 *         // stub inputAdapter.applyPatchById(...)
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MvcControllerPatchByIdMultiStrategy
 * @since  0.9.0
 */
public interface MvcControllerPatchByIdTest extends MvcControllerWritableTestBase {

    /**
     * Returns a valid RFC 6902 JSON-patch request body — a JSON
     * array of {@code op}/{@code path}/{@code value} operations.
     *
     * @return The JSON-patch body.
     */
    String getValidJsonPatchBody();

    /**
     * Returns a valid RFC 7396 merge-patch request body — a sparse
     * JSON object whose {@code null} fields are interpreted as
     * column-clear instructions.
     *
     * @return The merge-patch body.
     */
    String getValidMergePatchBody();

    /**
     * Returns a valid {@code application/json} deep-merge request
     * body — a sparse JSON object whose {@code null} fields are
     * ignored.
     *
     * @return The deep-merge body.
     */
    String getValidDeepMergeBody();

    /**
     * Stubs the input adapter so that a patch call against the
     * given {@code idPath} returns a successful response,
     * regardless of which of the three patch strategies the
     * request used.
     *
     * @param idPath The ID path segment used in the request.
     */
    void stubPatchByIdSuccess(String idPath);

    @Test
    @DisplayName("Should return 200 when json-patch+json body is" + " applied")
    default void shouldReturn200WhenJsonPatchBodyIsApplied() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubPatchByIdSuccess(idPath);

        // Act / Assert
        getMockMvc().perform(patch(getBasePath() + "/" + idPath).contentType("application/json-patch+json")
            .content(getValidJsonPatchBody())
            .accept(MediaType.APPLICATION_JSON)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should return 200 when merge-patch+json body is" + " applied")
    default void shouldReturn200WhenMergePatchBodyIsApplied() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubPatchByIdSuccess(idPath);

        // Act / Assert
        getMockMvc().perform(patch(getBasePath() + "/" + idPath).contentType("application/merge-patch+json")
            .content(getValidMergePatchBody())
            .accept(MediaType.APPLICATION_JSON)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should return 200 when application/json deep-merge" + " body is applied")
    default void shouldReturn200WhenDeepMergeBodyIsApplied() throws Exception {

        // Arrange
        final String idPath = getValidIdPath();
        stubPatchByIdSuccess(idPath);

        // Act / Assert
        getMockMvc().perform(patch(getBasePath() + "/" + idPath).contentType(MediaType.APPLICATION_JSON)
            .content(getValidDeepMergeBody())
            .accept(MediaType.APPLICATION_JSON)).andExpect(status().isOk());
    }
}
