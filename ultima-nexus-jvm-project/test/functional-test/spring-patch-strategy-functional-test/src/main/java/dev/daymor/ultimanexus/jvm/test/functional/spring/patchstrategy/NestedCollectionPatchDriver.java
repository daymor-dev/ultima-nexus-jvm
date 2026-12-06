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
 * HTTP drivers and read-back assertions for the nested
 * element-collection functional suite. Split out of
 * {@link NestedCollectionPatchBodies} (which holds the wire-body
 * builders) to keep each class under PMD's method-count budget.
 *
 * @author Malcolm Rozé
 * @see    NestedCollectionPatchBodies
 * @since  0.9.0
 */
final class NestedCollectionPatchDriver {

    /** HTTP 200 status returned by a successful PATCH. */
    private static final int HTTP_OK = 200;

    /** HTTP 400 status returned by a rejected operation. */
    private static final int HTTP_BAD_REQUEST = 400;

    /** Find-all query parameter that eager-fetches the nested element-collection for read-back. */
    private static final String EXPAND_PARAM = "?expand=";

    /** JSON-path prefix to the first (only) row on the find-all response. */
    private static final String FIRST_ROW = "$.content[0].";

    private NestedCollectionPatchDriver() {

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
     * Asserts that every wire body is rejected with HTTP 400 Bad
     * Request — one assertion over a set of malformed inputs.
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
     * Reads the seeded entity back through the find-all endpoint with
     * {@code ?expand=<embeddable>.<list>} and asserts the nested list
     * equals {@code expected} in order.
     *
     * @param test     the functional-test suite (HTTP client source).
     * @param field    the embeddable field name.
     * @param subField the nested list sub-field name.
     * @param expected the expected element list.
     */
    static void assertNestedListEquals(
        final FTTestBase test, final String field, final String subField, final List<String> expected) {

        test.requestClient()
            .get()
            .uri(test.getBasePath() + EXPAND_PARAM + field + "." + subField)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_ROW + field + "." + subField)
            .value((final List<String> actual) -> assertThat(actual).containsExactlyElementsOf(expected));
    }

    /**
     * Reads the seeded entity back and asserts the nested list is
     * {@code null} or empty.
     *
     * @param test     the functional-test suite (HTTP client source).
     * @param field    the embeddable field name.
     * @param subField the nested list sub-field name.
     */
    static void assertNestedListNullOrEmpty(final FTTestBase test, final String field, final String subField) {

        test.requestClient()
            .get()
            .uri(test.getBasePath() + EXPAND_PARAM + field + "." + subField)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_ROW + field + "." + subField)
            .value((final List<String> actual) -> assertThat(actual).isNullOrEmpty());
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
