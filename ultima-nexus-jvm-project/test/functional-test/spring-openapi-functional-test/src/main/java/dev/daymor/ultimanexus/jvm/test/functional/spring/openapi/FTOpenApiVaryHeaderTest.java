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

package dev.daymor.ultimanexus.jvm.test.functional.spring.openapi;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface verifying {@code Vary: Accept} is
 * emitted on read responses of media-type-versioned endpoints.
 *
 * <p>
 * When an entity's {@code @ApiMeta.versioning.strategy()} is
 * {@code MEDIA_TYPE}, the framework stamps {@code Vary: Accept}
 * on every read response so caches keyed on the URL alone do not
 * conflate different version negotiations. This default test
 * verifies that wire-level header.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class TagOpenApiVaryFT implements FTOpenApiVaryHeaderTest {
 *
 *     @Override
 *     public String getMediaTypeVersionedEndpointPath() {
 *
 *         return "/tags";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTOpenApiVaryHeaderTest extends FTTestBase {

    /** Expected token in the {@code Vary} header value. */
    String ACCEPT_TOKEN = "Accept";

    /**
     * Returns the path of an endpoint that participates in
     * {@code MEDIA_TYPE} versioning (its {@code @ApiMeta} versioning
     * strategy is {@code MEDIA_TYPE}).
     *
     * @return The path of a media-type-versioned endpoint.
     */
    String getMediaTypeVersionedEndpointPath();

    @Test
    @DisplayName("GET on media-type-versioned endpoint emits Vary: Accept")
    default void shouldEmitVaryAcceptOnMediaTypeVersionedRead() {

        // Act
        final HttpTestResult<byte[]> result = requestClient().get()
            .uri(getMediaTypeVersionedEndpointPath())
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .returnResult();

        // Assert
        final String vary = result.getResponseHeaders().getFirst(HttpHeaders.VARY);
        assertThat(vary).as("Vary on media-type-versioned read").isNotNull().contains(ACCEPT_TOKEN);
    }
}
