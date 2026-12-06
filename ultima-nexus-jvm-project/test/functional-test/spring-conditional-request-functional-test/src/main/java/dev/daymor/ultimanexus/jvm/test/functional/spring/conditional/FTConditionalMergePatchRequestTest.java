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
import org.springframework.http.MediaType;

/**
 * Functional test interface for the RFC 7232 {@code If-Match} contract on a JSON Merge Patch: a stale tag is rejected
 * with 412.
 *
 * <p>
 * The generator mixes this suite in only for a versioned entity that exposes a patch endpoint and serves the Merge
 * Patch strategy.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTConditionalWriteRequestTest
 * @since  0.9.0
 */
public interface FTConditionalMergePatchRequestTest extends FTConditionalWriteRequestTest {

    @Test
    @DisplayName("Merge Patch with a stale If-Match is rejected with 412")
    default void shouldRejectMergePatchWith412WhenIfMatchIsStale() {

        final String idPath = createAndPersistEntityReturningIdPath();

        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(MERGE_PATCH_TYPE))
            .header(HttpHeaders.IF_MATCH, STALE_ETAG)
            .body(getConditionalMergePatchBody())
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_PRECONDITION_FAILED);
    }
}
