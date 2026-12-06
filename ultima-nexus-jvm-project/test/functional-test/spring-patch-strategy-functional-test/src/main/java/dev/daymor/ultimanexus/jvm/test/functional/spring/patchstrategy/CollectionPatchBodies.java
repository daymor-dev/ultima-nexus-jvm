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

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * RFC 6902 / RFC 7396 wire-body builders and HTTP drivers for the
 * collection-ops functional suite. Kept out of
 * {@link FTPatchCollectionOpsTest} so that interface stays under
 * PMD's method-count budget; the drivers operate on the suite through
 * its public {@link FTTestBase} client API.
 *
 * @author Malcolm Rozé
 * @see    FTPatchCollectionOpsTest
 * @since  0.9.0
 */
final class CollectionPatchBodies {

    /** RFC 6902 {@code add} operation verb. */
    private static final String OP_ADD = "add";

    /** RFC 6902 {@code replace} operation verb. */
    private static final String OP_REPLACE = "replace";

    /** RFC 6902 {@code remove} operation verb. */
    private static final String OP_REMOVE = "remove";

    /** Opening fragment of a single-operation RFC 6902 patch array, before the op verb. */
    private static final String JSON_OP_PREFIX = "[{\"op\":\"";

    /** Fragment joining the op verb to the pointer in an RFC 6902 operation. */
    private static final String JSON_PATH_PREFIX = "\",\"path\":\"/";

    /** Fragment joining a pointer to an unquoted (array) value in an RFC 6902 operation. */
    private static final String JSON_VALUE_ARRAY = "\",\"value\":";

    /** Fragment joining a pointer to a quoted (scalar) value in an RFC 6902 operation. */
    private static final String JSON_VALUE_SCALAR = "\",\"value\":\"";

    /** Closing fragment of an RFC 6902 operation with an unquoted (array) value. */
    private static final String JSON_CLOSE_ARRAY = "}]";

    /** Closing fragment of an RFC 6902 operation with a quoted (scalar) value. */
    private static final String JSON_CLOSE_SCALAR = "\"}]";

    private CollectionPatchBodies() {

        // Not instantiable
    }

    /**
     * Builds a JSON Patch {@code replace} of the whole collection.
     *
     * @param  field  the collection field name.
     * @param  values the replacement element list.
     * @return        the RFC 6902 wire body.
     */
    static String replaceWholeArray(final String field, final List<String> values) {

        return JSON_OP_PREFIX
            + OP_REPLACE
            + JSON_PATH_PREFIX
            + field
            + JSON_VALUE_ARRAY
            + jsonArray(values)
            + JSON_CLOSE_ARRAY;
    }

    /**
     * Builds a JSON Patch {@code add} of the whole collection.
     *
     * @param  field  the collection field name.
     * @param  values the element list to add.
     * @return        the RFC 6902 wire body.
     */
    static String addWholeArray(final String field, final List<String> values) {

        return JSON_OP_PREFIX
            + OP_ADD
            + JSON_PATH_PREFIX
            + field
            + JSON_VALUE_ARRAY
            + jsonArray(values)
            + JSON_CLOSE_ARRAY;
    }

    /**
     * Builds a JSON Patch {@code add} of one element at an index.
     *
     * @param  field the collection field name.
     * @param  index the RFC 6901 array index (or {@code -}).
     * @param  value the element value.
     * @return       the RFC 6902 wire body.
     */
    static String addElement(final String field, final String index, final String value) {

        return JSON_OP_PREFIX
            + OP_ADD
            + JSON_PATH_PREFIX
            + field
            + "/"
            + index
            + JSON_VALUE_SCALAR
            + value
            + JSON_CLOSE_SCALAR;
    }

    /**
     * Builds a JSON Patch {@code replace} of one element at an index.
     *
     * @param  field the collection field name.
     * @param  index the RFC 6901 array index.
     * @param  value the replacement value.
     * @return       the RFC 6902 wire body.
     */
    static String replaceElement(final String field, final String index, final String value) {

        return JSON_OP_PREFIX
            + OP_REPLACE
            + JSON_PATH_PREFIX
            + field
            + "/"
            + index
            + JSON_VALUE_SCALAR
            + value
            + JSON_CLOSE_SCALAR;
    }

    /**
     * Builds a JSON Patch {@code remove} of one element at an index.
     *
     * @param  field the collection field name.
     * @param  index the RFC 6901 array index (or {@code -}).
     * @return       the RFC 6902 wire body.
     */
    static String removeElement(final String field, final String index) {

        return JSON_OP_PREFIX + OP_REMOVE + JSON_PATH_PREFIX + field + "/" + index + JSON_CLOSE_SCALAR;
    }

    /**
     * Builds a JSON Patch {@code remove} of the whole collection.
     *
     * @param  field the collection field name.
     * @return       the RFC 6902 wire body.
     */
    static String removeWholeArray(final String field) {

        return JSON_OP_PREFIX + OP_REMOVE + JSON_PATH_PREFIX + field + JSON_CLOSE_SCALAR;
    }

    /**
     * Builds a Merge Patch wholesale replacement of the collection.
     *
     * @param  field  the collection field name.
     * @param  values the replacement element list.
     * @return        the RFC 7396 wire body.
     */
    static String mergeWholeArray(final String field, final List<String> values) {

        return "{\"" + field + "\":" + jsonArray(values) + "}";
    }

    /**
     * Builds a Merge Patch that clears the collection with an explicit
     * {@code null}.
     *
     * @param  field the collection field name.
     * @return       the RFC 7396 wire body.
     */
    static String mergeNullField(final String field) {

        return "{\"" + field + "\":null}";
    }

    /**
     * Builds a Merge Patch with a scalar (non-array) value for a
     * collection field — rejected for a collection target.
     *
     * @param  field the collection field name.
     * @param  value the scalar value.
     * @return       the RFC 7396 wire body.
     */
    static String mergeScalarField(final String field, final String value) {

        return "{\"" + field + "\":\"" + value + "\"}";
    }

    private static String jsonArray(final List<String> values) {

        final StringBuilder builder = new StringBuilder("[");

        for (int i = 0; i < values.size(); i++) {

            if (i > 0) {

                builder.append(',');
            }
            builder.append('"').append(values.get(i)).append('"');
        }
        return builder.append(']').toString();
    }
}
