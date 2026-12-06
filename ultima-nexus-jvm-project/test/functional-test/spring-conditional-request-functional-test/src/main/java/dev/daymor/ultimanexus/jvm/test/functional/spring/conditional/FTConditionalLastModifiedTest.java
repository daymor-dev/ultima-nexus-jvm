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

package dev.daymor.ultimanexus.jvm.test.functional.spring.conditional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface for the {@code Last-Modified} validator of an
 * RFC 7232 read: the read carries it and a re-request with a matching
 * {@code If-Modified-Since} answers {@code 304 Not Modified}.
 *
 * <p>
 * The framework stamps a {@code Last-Modified} only on an auditable entity
 * (one with a modification timestamp), and the generator mixes this suite in
 * only for such an entity, so no test here depends on a runtime condition.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTConditionalRequestTest
 * @since  0.9.0
 */
public interface FTConditionalLastModifiedTest extends FTConditionalRequestTestBase {

    @Test
    @DisplayName("GET /{id} carries the Last-Modified validator when auditable")
    default void shouldEmitLastModifiedValidatorOnRead() {

        final String idPath = createAndPersistEntityReturningIdPath();
        requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .exists(HttpHeaders.LAST_MODIFIED);
    }

    @Test
    @DisplayName("GET /{id} with If-Modified-Since matching Last-Modified returns 304")
    default void shouldReturn304WhenIfModifiedSinceHitsCurrentTimestamp() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();
        final HttpTestResult<byte[]> first = requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult();
        final String lastModified = first.getResponseHeaders().getFirst(HttpHeaders.LAST_MODIFIED);
        assertThat(lastModified).as("Last-Modified from initial GET").isNotBlank();

        // Act / Assert
        requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .header(HttpHeaders.IF_MODIFIED_SINCE, lastModified)
            .exchange()
            .expectStatus()
            .isNotModified();
    }
}
