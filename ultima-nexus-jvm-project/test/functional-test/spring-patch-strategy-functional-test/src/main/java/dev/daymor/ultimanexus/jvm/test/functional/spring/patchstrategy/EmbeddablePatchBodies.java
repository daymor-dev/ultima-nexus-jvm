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

import java.util.Map;

import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Whole-embeddable PATCH wire-body builders and HTTP drivers for the
 * embeddable-ops functional suite. Kept out of
 * {@link FTPatchEmbeddableOpsBase} so that interface stays under PMD's
 * method-count budget; the drivers operate on the suite through its
 * public {@link FTTestBase} client API.
 *
 * @author Malcolm Rozé
 * @see    FTPatchEmbeddableOpsBase
 * @since  0.9.0
 */
final class EmbeddablePatchBodies {

    /** HTTP 200 status returned by a successful PATCH. */
    private static final int HTTP_OK = 200;

    /** Closes a member name and opens its quoted string value. */
    private static final String NAME_TO_VALUE = "\":\"";

    /** Closing fragment of a single-operation patch array ending in a quoted value. */
    private static final String OP_CLOSE = "\"}]";

    private EmbeddablePatchBodies() {

        // Not instantiable
    }

    /**
     * Builds a JSON Patch wholesale {@code replace} of the embeddable
     * with a one-sub-field object value.
     *
     * @param  field    the embeddable field name.
     * @param  subField the sub-field to set.
     * @param  value    the sub-field value.
     * @return          the RFC 6902 wire body.
     */
    static String jsonReplaceWhole(final String field, final String subField, final String value) {

        return "[{\"op\":\"replace\",\"path\":\"/"
            + field
            + "\",\"value\":{\""
            + subField
            + NAME_TO_VALUE
            + value
            + "\"}}]";
    }

    /**
     * Builds a JSON Patch {@code remove} of a single embeddable
     * sub-field.
     *
     * @param  field    the embeddable field name.
     * @param  subField the sub-field to remove.
     * @return          the RFC 6902 wire body.
     */
    static String jsonRemoveSubField(final String field, final String subField) {

        return "[{\"op\":\"remove\",\"path\":\"/" + field + "/" + subField + OP_CLOSE;
    }

    /**
     * Builds a Merge Patch that clears the embeddable with an explicit
     * {@code null}.
     *
     * @param  field the embeddable field name.
     * @return       the RFC 7396 wire body.
     */
    static String mergeNullField(final String field) {

        return "{\"" + field + "\":null}";
    }

    /**
     * Populates the embeddable sub-field through a JSON Patch
     * {@code add} so the later remove / clear has a value to act on.
     * {@code add} on a sub-path of a null embeddable auto-instantiates
     * the embeddable.
     *
     * @param test     the functional-test suite (HTTP client source).
     * @param idPath   the seeded entity's id path segment.
     * @param field    the embeddable field name.
     * @param subField the sub-field to seed.
     * @param value    the value to seed.
     */
    static void establishSubField(
        final FTTestBase test, final String idPath, final String field, final String subField, final String value) {

        patch(test, idPath, FTPatchEmbeddableOpsBase.JSON_PATCH_TYPE,
            "[{\"op\":\"add\",\"path\":\"/" + field + "/" + subField + "\",\"value\":\"" + value + OP_CLOSE);
    }

    /**
     * Populates the embeddable sub-field through a Merge Patch so the
     * later clear has a value to act on, for an entity that serves no
     * JSON Patch.
     *
     * @param test     the functional-test suite (HTTP client source).
     * @param idPath   the seeded entity's id path segment.
     * @param field    the embeddable field name.
     * @param subField the sub-field to seed.
     * @param value    the value to seed.
     */
    static void establishSubFieldByMerge(
        final FTTestBase test, final String idPath, final String field, final String subField, final String value) {

        patch(test, idPath, FTPatchEmbeddableOpsBase.MERGE_PATCH_TYPE,
            "{\"" + field + "\":{\"" + subField + NAME_TO_VALUE + value + "\"}}");
    }

    /**
     * Applies the patch and asserts the embeddable sub-field reads back
     * equal to {@code expected}.
     *
     * @param test      the functional-test suite (HTTP client source).
     * @param idPath    the seeded entity's id path segment.
     * @param mediaType the strategy-selecting {@code Content-Type}.
     * @param body      the wire payload.
     * @param jsonPath  the JSON path reading the embeddable sub-field.
     * @param expected  the expected sub-field value.
     */
    static void assertSubFieldEquals(
        final FTTestBase test, final String idPath, final String mediaType, final String body, final String jsonPath,
        final String expected) {

        patch(test, idPath, mediaType, body);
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

    /**
     * Applies the patch and asserts the targeted embeddable sub-field
     * reads back cleared. Two serializations are both valid: a still-
     * present embeddable with the sub-field set to an explicit
     * {@code null} (generated-wrapper embeddable), or the whole
     * embeddable absent / {@code null} (a directly-embedded
     * {@code @GenerateDto(NONE)} record whose components are all
     * {@code null}). The assertion reads the whole embeddable and
     * accepts either shape, requiring only that the sub-field is not
     * its seeded value.
     *
     * @param test      the functional-test suite (HTTP client source).
     * @param idPath    the seeded entity's id path segment.
     * @param mediaType the strategy-selecting {@code Content-Type}.
     * @param body      the wire payload.
     * @param field     the embeddable field name.
     * @param subField  the sub-field name expected to be cleared.
     */
    static void assertSubFieldCleared(
        final FTTestBase test, final String idPath, final String mediaType, final String body, final String field,
        final String subField) {

        patch(test, idPath, mediaType, body);
        test.requestClient()
            .get()
            .uri(test.getBasePath() + "/" + idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$")
            .value((final Map<String, Object> entity) -> assertSubFieldCleared(entity, field, subField));
    }

    private static
        void assertSubFieldCleared(final Map<String, Object> entity, final String field, final String subField) {

        final Object embeddable = entity.get(field);

        if (embeddable instanceof final Map<?, ?> map) {

            assertThat(map.get(subField)).isNull();
        }
    }

    private static void patch(final FTTestBase test, final String idPath, final String mediaType, final String body) {

        test.requestClient()
            .patch()
            .uri(test.getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(mediaType))
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK);
    }
}
