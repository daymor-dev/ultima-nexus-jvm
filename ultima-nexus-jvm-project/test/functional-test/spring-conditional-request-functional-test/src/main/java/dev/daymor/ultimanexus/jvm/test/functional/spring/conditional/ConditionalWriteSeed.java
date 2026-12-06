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

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Seeds an entity and reads its current {@code ETag}, shared by the PUT, PATCH and DELETE conditional-write suites.
 *
 * @author Malcolm Rozé
 * @see    FTConditionalWriteRequestTest
 * @since  0.9.0
 */
final class ConditionalWriteSeed {

    private ConditionalWriteSeed() {

        // Not instantiable
    }

    /**
     * Seeds one entity and reads its current {@code ETag}.
     *
     * @param  test the suite (HTTP client and seed source)
     * @return      the id path segment and the current {@code ETag}
     */
    static String[] seedEntityAndReadEtag(final FTConditionalRequestTestBase test) {

        final String idPath = test.createAndPersistEntityReturningIdPath();
        final HttpTestResult<byte[]> read = test.requestClient()
            .get()
            .uri(test.getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult();
        final String etag = read.getResponseHeaders().getETag();
        assertThat(etag).as(FTConditionalWriteRequestTest.SEEDED_ETAG_LABEL).isNotBlank();
        return new String[] {
            idPath, etag
        };
    }
}
