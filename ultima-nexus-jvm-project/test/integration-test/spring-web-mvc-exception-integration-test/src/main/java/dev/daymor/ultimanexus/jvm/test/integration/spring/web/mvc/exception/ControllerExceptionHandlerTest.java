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

package dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception.ControllerExceptionHandler;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test interface for
 * {@link ControllerExceptionHandler}.
 *
 * <p>
 * Implement this interface in your test class and annotate with
 * {@code @WebMvcTest} to verify that the global exception handler
 * correctly converts {@code NotFoundException} and
 * {@code InvalidInputException} into RFC 9457 problem-detail
 * responses. Provide a {@code @MockitoBean} for the input adapter
 * and stub it to throw the expected exceptions.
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
 * class CompanyExceptionHandlerIT implements ControllerExceptionHandlerTest {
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
 *     public String getNotFoundRequestPath() {
 *
 *         return "/companies/" + UUID.randomUUID();
 *     }
 *
 *     @Override
 *     public void stubNotFoundRequest() {
 *
 *         // stub to throw NotFoundException
 *     }
 *
 *     @Override
 *     public String getInvalidInputRequestPath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public void stubInvalidInputRequest() {
 *
 *         // stub to throw InvalidInputException
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ControllerExceptionHandler
 * @since  0.9.0
 */
public interface ControllerExceptionHandlerTest {

    /**
     * JSON path expression for the status field in a problem
     * detail.
     */
    String JSON_STATUS = "$.status";

    /**
     * JSON path expression for the title field in a problem
     * detail.
     */
    String JSON_TITLE = "$.title";

    /**
     * HTTP 404 Not Found status code.
     */
    int HTTP_NOT_FOUND = 404;

    /**
     * HTTP 400 Bad Request status code.
     */
    int HTTP_BAD_REQUEST = 400;

    /**
     * Returns the {@link MockMvc} instance for performing requests.
     *
     * @return The MockMvc instance.
     */
    MockMvc getMockMvc();

    /**
     * Returns the request path that triggers a not-found scenario.
     *
     * @return A request path that results in a 404.
     */
    String getNotFoundRequestPath();

    /**
     * Stubs the input adapter so that a request to
     * {@link #getNotFoundRequestPath()} throws a
     * {@code NotFoundException}.
     */
    void stubNotFoundRequest();

    /**
     * Returns the request path that triggers an invalid-input
     * scenario.
     *
     * @return A request path that results in a 400.
     */
    String getInvalidInputRequestPath();

    /**
     * Stubs the input adapter so that a request to
     * {@link #getInvalidInputRequestPath()} throws an
     * {@code InvalidInputException}.
     */
    void stubInvalidInputRequest();

    @Test
    @DisplayName("Should return 404 with problem detail for" + " NotFoundException")
    default void shouldReturn404WithProblemDetailForNotFound() throws Exception {

        // Arrange
        stubNotFoundRequest();

        // Act / Assert
        getMockMvc().perform(get(getNotFoundRequestPath()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath(JSON_STATUS).value(HTTP_NOT_FOUND))
            .andExpect(jsonPath(JSON_TITLE).value("not_found"));
    }

    @Test
    @DisplayName("Should return 400 with problem detail for" + " InvalidInputException")
    default void shouldReturn400WithProblemDetailForInvalidInput() throws Exception {

        // Arrange
        stubInvalidInputRequest();

        // Act / Assert
        getMockMvc().perform(get(getInvalidInputRequestPath()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath(JSON_STATUS).value(HTTP_BAD_REQUEST))
            .andExpect(jsonPath(JSON_TITLE).value("invalid_input"));
    }
}
