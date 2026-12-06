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
 * Functional test interface for the {@code ETag} validator of an RFC 7232
 * read: the read carries it and a re-request with a matching
 * {@code If-None-Match} answers {@code 304 Not Modified}.
 *
 * <p>
 * The framework stamps an {@code ETag} only on an optimistic-lock versioned
 * entity, and the generator mixes this suite in only for such an entity, so
 * no test here depends on a runtime condition.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTConditionalRequestTest
 * @since  0.9.0
 */
public interface FTConditionalEtagTest extends FTConditionalRequestTestBase {

    /** Assertion label reused across tests that read the initial ETag. */
    String INITIAL_ETAG_LABEL = "ETag from initial GET";

    @Test
    @DisplayName("GET /{id} carries the ETag validator when versioned")
    default void shouldEmitEtagValidatorOnRead() {

        final String idPath = createAndPersistEntityReturningIdPath();
        requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .exists(HttpHeaders.ETAG);
    }

    @Test
    @DisplayName("GET /{id} with If-None-Match matching ETag returns 304")
    default void shouldReturn304WhenIfNoneMatchHitsCurrentEtag() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();
        final HttpTestResult<byte[]> first = requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult();
        final String etag = first.getResponseHeaders().getETag();
        assertThat(etag).as(INITIAL_ETAG_LABEL).isNotBlank();

        // Act / Assert
        requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .header(HttpHeaders.IF_NONE_MATCH, etag)
            .exchange()
            .expectStatus()
            .isNotModified();
    }
}
