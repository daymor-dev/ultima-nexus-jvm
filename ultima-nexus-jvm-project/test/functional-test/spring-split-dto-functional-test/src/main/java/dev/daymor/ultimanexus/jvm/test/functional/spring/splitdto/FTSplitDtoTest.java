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

package dev.daymor.ultimanexus.jvm.test.functional.spring.splitdto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the SPLIT-DTO wire-shape contracts on an
 * entity whose request and response shapes are physically distinct (a
 * SPLIT / SINGLE DTO topology with a server-owned read-only field).
 *
 * <p>
 * Two contracts distinguish a split wire shape from a SAME one. First, a
 * field marked {@code @DtoField(readOnly = true)} lives on the response
 * shape but not the request shape, so a {@code POST} body that carries it
 * is rejected with {@code 400} — the request type has no such property.
 * Second, a successful create echoes that server-owned field back on the
 * response, where it is computed or populated server-side. The suite
 * gates on a save surface and a resolved read-only field; the generator
 * overrides the request-body and response-path hooks per entity.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class BlogPostFT implements FTSplitDtoTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/blog-posts";
 *     }
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"title\":\"Hello\",\"body\":\"World\"}";
 *     }
 *
 *     @Override
 *     public String getServerOwnedFieldRejectionBody() {
 *
 *         return "{\"title\":\"Hello\",\"body\":\"World\",\"computedTotal\":\"server-owned\"}";
 *     }
 *
 *     @Override
 *     public String getServerOwnedFieldResponsePath() {
 *
 *         return "$.computedTotal";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTSplitDtoTest extends FTTestBase {

    /**
     * Returns the standard valid create body — every writable top-level
     * scalar with a constraint-satisfying value, and no server-owned
     * field.
     *
     * @return The valid create request body.
     */
    String getValidInputJson();

    /**
     * Returns a create body that additionally carries the server-owned
     * read-only field the request shape does not accept.
     *
     * @return The read-only-field-bearing request body.
     */
    String getServerOwnedFieldRejectionBody();

    /**
     * Returns the JSON path reading the server-owned read-only field on
     * the create response (for example {@code $.computedTotal}).
     *
     * @return The response JSON path for the read-only field.
     */
    String getServerOwnedFieldResponsePath();

    /**
     * Posts a body carrying the server-owned read-only field and confirms
     * the request is rejected — the field is not part of the request
     * shape.
     */
    @Test
    @DisplayName("POST carrying a server-owned read-only field is rejected with 400")
    default void shouldRejectServerOwnedFieldInRequest() {

        assertPostRejected(getServerOwnedFieldRejectionBody());
    }

    /**
     * Posts the valid create body and confirms the server-owned read-only
     * field is present on the response, populated server-side.
     */
    @Test
    @DisplayName("Create response echoes the server-owned read-only field")
    default void shouldExposeServerOwnedFieldOnResponse() {

        assertCreateResponseHasField(getValidInputJson(), getServerOwnedFieldResponsePath());
    }

    private void assertPostRejected(final String body) {

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isBadRequest();
    }

    private void assertCreateResponseHasField(final String body, final String jsonPath) {

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .jsonPath(jsonPath)
            .exists();
    }
}
