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

package dev.daymor.ultimanexus.jvm.test.functional.spring.patchstrategy;

import java.util.List;

import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * HTTP drivers and read-back assertions for the collection-ops
 * functional suite. Split out of {@link CollectionPatchBodies} (which
 * holds the wire-body builders) to keep each class under PMD's
 * method-count budget.
 *
 * @author Malcolm Rozé
 * @see    CollectionPatchBodies
 * @since  0.9.0
 */
final class CollectionPatchDriver {

    /** HTTP 200 status returned by a successful PATCH. */
    private static final int HTTP_OK = 200;

    /** HTTP 400 status returned by RFC 6901 pointer rejections. */
    private static final int HTTP_BAD_REQUEST = 400;

    /** Find-all query parameter that eager-fetches a lazy collection for read-back. */
    private static final String EXPAND_PARAM = "?expand=";

    /** JSON path to the first (only) row's named field on the find-all response. */
    private static final String FIRST_ROW_FIELD = "$.content[0].";

    private CollectionPatchDriver() {

        // Not instantiable
    }

    /**
     * Sends a PATCH and asserts an HTTP 200 OK response.
     *
     * @param test      the functional-test suite (HTTP client source).
     * @param idPath    the seeded entity's id path segment.
     * @param mediaType the strategy-selecting {@code Content-Type}.
     * @param body      the wire payload.
     */
    static
        void patchExpectingOk(final FTTestBase test, final String idPath, final String mediaType, final String body) {

        patch(test, idPath, mediaType, body, HTTP_OK);
    }

    /**
     * Sends a PATCH and asserts an HTTP 400 Bad Request response.
     *
     * @param test      the functional-test suite (HTTP client source).
     * @param idPath    the seeded entity's id path segment.
     * @param mediaType the strategy-selecting {@code Content-Type}.
     * @param body      the wire payload.
     */
    static void assertPatchRejected(
        final FTTestBase test, final String idPath, final String mediaType, final String body) {

        patch(test, idPath, mediaType, body, HTTP_BAD_REQUEST);
    }

    /**
     * Asserts that every wire body in {@code bodies} is rejected with
     * HTTP 400 Bad Request — one assertion over a set of malformed
     * inputs.
     *
     * @param test      the functional-test suite (HTTP client source).
     * @param idPath    the seeded entity's id path segment.
     * @param mediaType the strategy-selecting {@code Content-Type}.
     * @param bodies    the malformed wire payloads.
     */
    static void assertAllPatchesRejected(
        final FTTestBase test, final String idPath, final String mediaType, final List<String> bodies) {

        for (final String body: bodies) {

            patch(test, idPath, mediaType, body, HTTP_BAD_REQUEST);
        }
    }

    /**
     * Reads the single seeded entity back through the filtered
     * find-all endpoint with {@code ?expand=<field>} — the only read
     * path that eagerly fetches a lazy {@code @ElementCollection} when
     * {@code spring.jpa.open-in-view} is disabled — and asserts the
     * named collection equals {@code expected}, honouring order only
     * when {@code ordered}. The {@code @BeforeEach} database-clean
     * leaves exactly one row, so the assertion reads {@code $.content[0]}.
     *
     * @param test     the functional-test suite (HTTP client source).
     * @param field    the collection field name.
     * @param expected the expected element list.
     * @param ordered  whether element order is significant.
     */
    static void assertCollectionEquals(
        final FTTestBase test, final String field, final List<String> expected, final boolean ordered) {

        test.requestClient()
            .get()
            .uri(test.getBasePath() + EXPAND_PARAM + field)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_ROW_FIELD + field)
            .value((final List<String> actual) -> assertCollection(actual, expected, ordered));
    }

    /**
     * Reads the seeded entity back and asserts the named collection is
     * either absent / {@code null} or an empty list — the result of a
     * wholesale {@code remove} or {@code null} clear.
     *
     * @param test  the functional-test suite (HTTP client source).
     * @param field the collection field name.
     */
    static void assertCollectionNullOrEmpty(final FTTestBase test, final String field) {

        test.requestClient()
            .get()
            .uri(test.getBasePath() + EXPAND_PARAM + field)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_ROW_FIELD + field)
            .value((final List<String> actual) -> assertThat(actual).isNullOrEmpty());
    }

    private static
        void assertCollection(final List<String> actual, final List<String> expected, final boolean ordered) {

        if (ordered) {

            assertThat(actual).containsExactlyElementsOf(expected);
        } else {

            assertThat(actual).containsExactlyInAnyOrderElementsOf(expected);
        }
    }

    private static void patch(
        final FTTestBase test, final String idPath, final String mediaType, final String body, final int status) {

        test.requestClient()
            .patch()
            .uri(test.getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(mediaType))
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(status);
    }
}
