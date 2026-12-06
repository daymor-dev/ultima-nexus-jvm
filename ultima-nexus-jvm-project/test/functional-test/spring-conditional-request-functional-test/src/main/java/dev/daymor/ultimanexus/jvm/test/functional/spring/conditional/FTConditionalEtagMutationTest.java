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
 * Functional test interface for the {@code ETag} after a server-side
 * mutation: the previously captured {@code If-None-Match} no longer matches
 * and the read answers {@code 200 OK} with a fresh body.
 *
 * <p>
 * The mutation is made through the {@link #mutateAndPersistEntity(String)}
 * back door, a direct persistence write that bypasses the controller. A
 * {@code @Cached} entity keeps serving the prior representation (with its
 * prior {@code ETag}) until the cache is evicted, so the generator mixes this
 * suite in only for a versioned entity that is not cached.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTConditionalRequestTest
 * @since  0.9.0
 */
public interface FTConditionalEtagMutationTest extends FTConditionalRequestTestBase {

    /** Assertion label for the ETag read before the mutation. */
    String MUTATION_ETAG_LABEL = "ETag from initial GET";

    @Test
    @DisplayName("GET /{id} with stale ETag after mutation returns 200 with fresh body")
    default void shouldReturn200WhenEtagBecomesStaleAfterMutation() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();
        final HttpTestResult<byte[]> first = requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult();
        final String staleEtag = first.getResponseHeaders().getETag();
        assertThat(staleEtag).as(MUTATION_ETAG_LABEL).isNotBlank();
        mutateAndPersistEntity(idPath);

        // Act / Assert
        requestClient().get()
            .uri(getBasePath() + "/" + idPath)
            .header(HttpHeaders.IF_NONE_MATCH, staleEtag)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .exists(HttpHeaders.ETAG);
    }
}
