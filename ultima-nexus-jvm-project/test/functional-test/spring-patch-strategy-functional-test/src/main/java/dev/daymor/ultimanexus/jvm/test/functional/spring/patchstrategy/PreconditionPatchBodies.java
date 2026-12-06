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
 * RFC 6902 {@code op:test} wire-body builders and HTTP drivers for the
 * precondition functional suite. Kept out of
 * {@link FTPatchTestPreconditionTest} so that interface stays under
 * PMD's method-count budget; the drivers operate on the suite through
 * its public {@link FTTestBase} client API.
 *
 * @author Malcolm Rozé
 * @see    FTPatchTestPreconditionTest
 * @since  0.9.0
 */
final class PreconditionPatchBodies {

    /** HTTP 200 status returned by a successful PATCH. */
    private static final int HTTP_OK = 200;

    /** HTTP 400 status returned by a failed precondition or rejection. */
    private static final int HTTP_BAD_REQUEST = 400;

    /** Opening fragment of an RFC 6902 patch array. */
    private static final String ARRAY_OPEN = "[";

    /** Closing fragment of an RFC 6902 patch array. */
    private static final String ARRAY_CLOSE = "]";

    /** Opening fragment of an RFC 6902 {@code test} operation, before the pointer. */
    private static final String TEST_PREFIX = "{\"op\":\"test\",\"path\":\"";

    /** Opening fragment of an RFC 6902 {@code replace} operation, before the pointer. */
    private static final String REPLACE_PREFIX = "{\"op\":\"replace\",\"path\":\"";

    /** Opening fragment of an RFC 6902 {@code add} operation, before the pointer. */
    private static final String ADD_PREFIX = "{\"op\":\"add\",\"path\":\"";

    /** Fragment joining a pointer to a quoted value in an RFC 6902 operation. */
    private static final String VALUE_INFIX = "\",\"value\":\"";

    /** Closing fragment of an RFC 6902 operation with a quoted value. */
    private static final String OP_CLOSE = "\"}";

    /** Operation separator inside an RFC 6902 patch array. */
    private static final String OP_SEPARATOR = ",";

    private PreconditionPatchBodies() {

        // Not instantiable
    }

    /**
     * Builds a single-op {@code test} patch array — used for enum and
     * pure-precondition cases that need no following mutation.
     *
     * @param  pointer the RFC 6901 pointer to test.
     * @param  value   the value the pointer is asserted to equal.
     * @return         the RFC 6902 wire body.
     */
    static String testOnly(final String pointer, final String value) {

        return ARRAY_OPEN + testOp(pointer, value) + ARRAY_CLOSE;
    }

    /**
     * Builds a two-op {@code test}-then-{@code replace} patch array.
     * When the precondition holds the replacement applies; when it
     * fails the whole patch is rejected atomically.
     *
     * @param  pointer     the RFC 6901 pointer for both operations.
     * @param  expected    the value the {@code test} op asserts.
     * @param  replacement the value the {@code replace} op writes.
     * @return             the RFC 6902 wire body.
     */
    static String testThenReplace(final String pointer, final String expected, final String replacement) {

        return ARRAY_OPEN + testOp(pointer, expected) + OP_SEPARATOR + replaceOp(pointer, replacement) + ARRAY_CLOSE;
    }

    /**
     * Builds a root-pointer {@code remove} patch array — an
     * architecturally rejected attempt to delete the whole document.
     *
     * @return the RFC 6902 wire body.
     */
    static String removeRootPointer() {

        return ARRAY_OPEN + "{\"op\":\"remove\",\"path\":\"\"}" + ARRAY_CLOSE;
    }

    /**
     * Builds a {@code replace} patch array targeting a field the entity
     * does not expose — rejected under strict pointer resolution.
     *
     * @return the RFC 6902 wire body.
     */
    static String replaceUnknownPath() {

        return ARRAY_OPEN + replaceOp("/unknownField", "anything") + ARRAY_CLOSE;
    }

    /**
     * Establishes a known value at a pointer through a standalone
     * {@code add}, so a later {@code test} has a deterministic value to
     * assert. {@code add} is used rather than {@code replace} so the
     * call also works when the minimal seed left the target member
     * unset (an enum field, for example).
     *
     * @param test    the functional-test suite (HTTP client source).
     * @param idPath  the seeded entity's id path segment.
     * @param pointer the RFC 6901 pointer to set.
     * @param value   the value to write.
     */
    static void establishValue(final FTTestBase test, final String idPath, final String pointer, final String value) {

        patch(test, idPath, FTPatchTestPreconditionTest.JSON_PATCH_TYPE,
            ARRAY_OPEN + addOp(pointer, value) + ARRAY_CLOSE, HTTP_OK);
    }

    /**
     * Sends a PATCH and asserts an HTTP 200 OK response — the held
     * precondition let the patch through.
     *
     * @param test      the functional-test suite (HTTP client source).
     * @param idPath    the seeded entity's id path segment.
     * @param mediaType the strategy-selecting {@code Content-Type}.
     * @param body      the wire payload.
     */
    static void assertPatchSucceeds(
        final FTTestBase test, final String idPath, final String mediaType, final String body) {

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
     * Asserts the matching-precondition patch applied — it returns 200
     * and the scalar field reads back as the replacement value.
     *
     * @param test        the functional-test suite (HTTP client source).
     * @param idPath      the seeded entity's id path segment.
     * @param body        the {@code test}-then-{@code replace} payload.
     * @param jsonPath    the JSON path reading the scalar field.
     * @param replacement the value the replace op wrote.
     */
    static void assertScalarPatchApplied(
        final FTTestBase test, final String idPath, final String body, final String jsonPath,
        final String replacement) {

        patch(test, idPath, FTPatchTestPreconditionTest.JSON_PATCH_TYPE, body, HTTP_OK);
        assertScalarEquals(test, idPath, jsonPath, replacement);
    }

    /**
     * Asserts the mismatching-precondition patch was rejected
     * atomically — it returns 400 and the scalar field still reads back
     * as the established value, proving the following replace never
     * applied.
     *
     * @param test        the functional-test suite (HTTP client source).
     * @param idPath      the seeded entity's id path segment.
     * @param body        the {@code test}-then-{@code replace} payload.
     * @param jsonPath    the JSON path reading the scalar field.
     * @param established the value established before the patch.
     */
    static void assertScalarPatchRolledBack(
        final FTTestBase test, final String idPath, final String body, final String jsonPath,
        final String established) {

        patch(test, idPath, FTPatchTestPreconditionTest.JSON_PATCH_TYPE, body, HTTP_BAD_REQUEST);
        assertScalarEquals(test, idPath, jsonPath, established);
    }

    private static void assertScalarEquals(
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

    private static String testOp(final String pointer, final String value) {

        return TEST_PREFIX + pointer + VALUE_INFIX + value + OP_CLOSE;
    }

    private static String replaceOp(final String pointer, final String value) {

        return REPLACE_PREFIX + pointer + VALUE_INFIX + value + OP_CLOSE;
    }

    private static String addOp(final String pointer, final String value) {

        return ADD_PREFIX + pointer + VALUE_INFIX + value + OP_CLOSE;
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
