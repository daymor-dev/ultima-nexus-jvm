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
 * RFC 6902 {@code move} / {@code copy} wire-body builders and HTTP
 * drivers for the move/copy functional suite. Kept out of
 * {@link FTPatchMoveCopyOpsTest} so that interface stays under PMD's
 * method-count budget; the drivers operate on the suite through its
 * public {@link FTTestBase} client API.
 *
 * @author Malcolm Rozé
 * @see    FTPatchMoveCopyOpsTest
 * @since  0.9.0
 */
final class MoveCopyPatchBodies {

    /** HTTP 200 status returned by a successful PATCH. */
    private static final int HTTP_OK = 200;

    /** Opening fragment of an RFC 6902 {@code copy} operation, before the source pointer. */
    private static final String COPY_PREFIX = "[{\"op\":\"copy\",\"from\":\"";

    /** Opening fragment of an RFC 6902 {@code move} operation, before the source pointer. */
    private static final String MOVE_PREFIX = "[{\"op\":\"move\",\"from\":\"";

    /** Opening fragment of an RFC 6902 {@code add} operation, before the pointer. */
    private static final String ADD_PREFIX = "[{\"op\":\"add\",\"path\":\"";

    /** Fragment joining a {@code from} source to its destination pointer. */
    private static final String PATH_INFIX = "\",\"path\":\"";

    /** Fragment joining an {@code add} pointer to its quoted value. */
    private static final String VALUE_INFIX = "\",\"value\":\"";

    /** Closing fragment of a single-operation patch array ending in a quoted value. */
    private static final String OP_CLOSE = "\"}]";

    private MoveCopyPatchBodies() {

        // Not instantiable
    }

    /**
     * Builds a {@code copy} patch array from {@code from} to
     * {@code path}.
     *
     * @param  from the RFC 6901 source pointer.
     * @param  path the RFC 6901 destination pointer.
     * @return      the RFC 6902 wire body.
     */
    static String copy(final String from, final String path) {

        return COPY_PREFIX + from + PATH_INFIX + path + OP_CLOSE;
    }

    /**
     * Builds a {@code move} patch array from {@code from} to
     * {@code path}.
     *
     * @param  from the RFC 6901 source pointer.
     * @param  path the RFC 6901 destination pointer.
     * @return      the RFC 6902 wire body.
     */
    static String move(final String from, final String path) {

        return MOVE_PREFIX + from + PATH_INFIX + path + OP_CLOSE;
    }

    /**
     * Establishes a known value at a pointer through an {@code add} so
     * the later move / copy has a deterministic value to relocate.
     * {@code add} on a sub-path of a null embeddable auto-instantiates
     * the embeddable, and on an existing scalar replaces its value.
     *
     * @param test    the functional-test suite (HTTP client source).
     * @param idPath  the seeded entity's id path segment.
     * @param pointer the RFC 6901 pointer to set.
     * @param value   the value to write.
     */
    static void establishValue(final FTTestBase test, final String idPath, final String pointer, final String value) {

        patch(test, idPath, ADD_PREFIX + pointer + VALUE_INFIX + value + OP_CLOSE);
    }

    /**
     * Asserts the {@code copy} left the scalar in place and duplicated
     * its value into the embeddable sub-field.
     *
     * @param test          the functional-test suite (HTTP client source).
     * @param idPath        the seeded entity's id path segment.
     * @param body          the {@code copy} payload.
     * @param scalarPath    the JSON path reading the scalar field.
     * @param embeddedPath  the JSON path reading the embeddable sub-field.
     * @param expectedValue the value expected at both endpoints.
     */
    static void assertCopyDuplicatesScalar(
        final FTTestBase test, final String idPath, final String body, final String scalarPath,
        final String embeddedPath, final String expectedValue) {

        patch(test, idPath, body);
        test.requestClient()
            .get()
            .uri(test.getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(scalarPath)
            .isEqualTo(expectedValue)
            .jsonPath(embeddedPath)
            .isEqualTo(expectedValue);
    }

    /**
     * Asserts the {@code move} relocated the embeddable sub-field into
     * the scalar and emptied the sub-field.
     *
     * @param test           the functional-test suite (HTTP client source).
     * @param idPath         the seeded entity's id path segment.
     * @param body           the {@code move} payload.
     * @param scalarPath     the JSON path reading the scalar field.
     * @param embeddedPath   the JSON path reading the embeddable sub-field.
     * @param relocatedValue the value moved from the sub-field into the scalar.
     */
    static void assertMoveRelocatesSubField(
        final FTTestBase test, final String idPath, final String body, final String scalarPath,
        final String embeddedPath, final String relocatedValue) {

        patch(test, idPath, body);
        test.requestClient()
            .get()
            .uri(test.getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(scalarPath)
            .isEqualTo(relocatedValue)
            .jsonPath(embeddedPath)
            .doesNotExist();
    }

    private static void patch(final FTTestBase test, final String idPath, final String body) {

        test.requestClient()
            .patch()
            .uri(test.getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(FTPatchMoveCopyOpsTest.JSON_PATCH_TYPE))
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK);
    }
}
