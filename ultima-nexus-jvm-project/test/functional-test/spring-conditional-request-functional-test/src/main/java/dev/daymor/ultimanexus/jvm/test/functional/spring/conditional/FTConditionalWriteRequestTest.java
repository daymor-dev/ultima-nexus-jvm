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
 * Functional test interface for RFC 7232 <em>write-side</em>
 * precondition handling on the generated {@code PUT} / {@code PATCH}
 * / {@code DELETE} endpoints of a {@code @Versioned} entity.
 *
 * <p>
 * The read-side contract ({@code If-None-Match} /
 * {@code If-Modified-Since} → 304, validator presence) is covered by
 * {@link FTConditionalRequestTest}. This suite covers the unsafe-method
 * {@code If-Match} precondition: a request whose {@code If-Match} tag
 * matches the resource's current {@code ETag} succeeds, a stale tag is
 * rejected with {@code 412 Precondition Failed}, and the wildcard
 * {@code If-Match: *} succeeds on an existing resource. Rather than
 * hard-coding the current validator, each test first reads the live
 * {@code ETag} from a {@code GET} and feeds it back, so the assertions
 * are independent of the framework's version-numbering scheme.
 * </p>
 *
 * <p>
 * Sub-tests for {@code PATCH} and {@code DELETE} are gated by default
 * toggles that the generator overrides to {@code false} when the
 * corresponding operation (or PATCH strategy) is not exposed, so a
 * partial-CRUD entity skips the inapplicable preconditions rather than
 * asserting against an endpoint that does not exist.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTConditionalRequestTest
 * @since  0.9.0
 */
public interface FTConditionalWriteRequestTest extends FTConditionalRequestTestBase {

    /** HTTP 412 status used by failed precondition checks. */
    int HTTP_PRECONDITION_FAILED = 412;

    /** Strong ETag literal that cannot match any current resource version. */
    String STALE_ETAG = "\"ft-stale-precondition\"";

    /** Wildcard tag value (RFC 7232 §3.1). */
    String WILDCARD = "*";

    /** Expected {@code Cache-Control} directive on write responses. */
    String CACHE_CONTROL_NO_STORE = "no-store";

    /** Assertion label reused across tests that read the seeded ETag. */
    String SEEDED_ETAG_LABEL = "ETag from the seeded entity";

    /** JSON Merge Patch media type. */
    String MERGE_PATCH_TYPE = "application/merge-patch+json";

    /**
     * Returns a full JSON request body for a {@code PUT} update of the
     * resource at {@code idPath}, carrying the id under the {@code id}
     * key to satisfy the id-must-match-path contract.
     *
     * @param  idPath the resource id path segment.
     * @return        The PUT request body.
     */
    String getConditionalWriteBody(String idPath);

    /**
     * Returns a JSON Merge Patch request body.
     *
     * @return The merge-patch request body.
     */
    String getConditionalMergePatchBody();

    @Test
    @DisplayName("PUT with If-Match matching the current ETag succeeds with Cache-Control: no-store")
    default void shouldAcceptPutWhenIfMatchMatchesCurrentEtag() {

        final String[] seed = ConditionalWriteSeed.seedEntityAndReadEtag(this);

        requestClient().put()
            .uri(getBasePath() + "/" + seed[0])
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.IF_MATCH, seed[1])
            .body(getConditionalWriteBody(seed[0]))
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
    }

    @Test
    @DisplayName("PUT with a stale If-Match is rejected with 412")
    default void shouldRejectPutWith412WhenIfMatchIsStale() {

        final String idPath = createAndPersistEntityReturningIdPath();

        requestClient().put()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.IF_MATCH, STALE_ETAG)
            .body(getConditionalWriteBody(idPath))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_PRECONDITION_FAILED);
    }

    @Test
    @DisplayName("PUT with If-Match: * succeeds on an existing resource")
    default void shouldAcceptPutWhenIfMatchWildcardOnExistingResource() {

        final String idPath = createAndPersistEntityReturningIdPath();

        requestClient().put()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.IF_MATCH, WILDCARD)
            .body(getConditionalWriteBody(idPath))
            .exchange()
            .expectStatus()
            .isOk();
    }
}
