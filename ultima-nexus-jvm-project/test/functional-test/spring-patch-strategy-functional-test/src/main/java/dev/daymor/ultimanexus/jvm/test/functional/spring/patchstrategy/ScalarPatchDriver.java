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

import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Wire-body builders and HTTP drivers shared by the scalar, enum and
 * embeddable PATCH operation suites: send one patch, read the entity
 * back and compare one JSON path.
 *
 * @author Malcolm Rozé
 * @see    FTPatchScalarJsonPatchTest
 * @see    FTPatchScalarMergePatchTest
 * @since  0.9.0
 */
final class ScalarPatchDriver {

    /** RFC 6902 JSON Patch media type. */
    static final String JSON_PATCH_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch media type. */
    static final String MERGE_PATCH_TYPE = "application/merge-patch+json";

    /** Closing fragment of a single-operation RFC 6902 patch array. */
    private static final String JSON_OP_CLOSE = "\"}]";

    /** Fragment separating a pointer from a value in an RFC 6902 operation. */
    private static final String JSON_OP_VALUE = "\",\"value\":\"";

    private ScalarPatchDriver() {

        // Not instantiable
    }

    /**
     * Builds a single-operation RFC 6902 {@code replace} patch.
     *
     * @param  pointer the RFC 6901 pointer.
     * @param  value   the replacement value.
     * @return         the wire body.
     */
    static String jsonReplace(final String pointer, final String value) {

        return "[{\"op\":\"replace\",\"path\":\"" + pointer + JSON_OP_VALUE + value + JSON_OP_CLOSE;
    }

    /**
     * Builds a single-operation RFC 6902 {@code add} patch.
     *
     * @param  pointer the RFC 6901 pointer.
     * @param  value   the value to add.
     * @return         the wire body.
     */
    static String jsonAdd(final String pointer, final String value) {

        return "[{\"op\":\"add\",\"path\":\"" + pointer + JSON_OP_VALUE + value + JSON_OP_CLOSE;
    }

    /**
     * Builds a one-member RFC 7396 merge document.
     *
     * @param  field the member name.
     * @param  value the member value.
     * @return       the wire body.
     */
    static String mergeField(final String field, final String value) {

        return "{\"" + field + "\":\"" + value + "\"}";
    }

    /**
     * Sends a PATCH and expects HTTP 200.
     *
     * @param test      the suite (HTTP client source).
     * @param idPath    the seeded entity's id path segment.
     * @param mediaType the strategy-selecting media type.
     * @param body      the wire body.
     */
    static
        void patchExpectingOk(final FTTestBase test, final String idPath, final String mediaType, final String body) {

        test.requestClient()
            .patch()
            .uri(test.getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(mediaType))
            .body(body)
            .exchange()
            .expectStatus()
            .isOk();
    }

    /**
     * Reads the entity back and asserts one JSON path.
     *
     * @param test     the suite (HTTP client source).
     * @param idPath   the seeded entity's id path segment.
     * @param jsonPath the JSON path to read.
     * @param expected the expected value.
     */
    static void assertJsonPathEquals(
        final FTTestBase test, final String idPath, final String jsonPath, final String expected) {

        test.requestClient()
            .get()
            .uri(test.getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(jsonPath)
            .isEqualTo(expected);
    }
}
