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
 * nested element-collection functional suite — operations on a
 * {@code List<String>} reached through a two-segment pointer such as
 * {@code /address/phoneNumbers}. Kept out of
 * {@link FTPatchNestedCollectionOpsBase} so that interface stays under
 * PMD's method-count budget; the drivers operate on the suite through
 * its public {@link FTTestBase} client API.
 *
 * @author Malcolm Rozé
 * @see    FTPatchNestedCollectionOpsBase
 * @since  0.9.0
 */
final class NestedCollectionPatchBodies {

    /** Opening fragment of a single-operation RFC 6902 patch array, before the op verb. */
    private static final String OP_PREFIX = "[{\"op\":\"";

    /** RFC 6902 {@code add} operation verb. */
    private static final String OP_ADD = "add";

    /** RFC 6902 {@code replace} operation verb. */
    private static final String OP_REPLACE = "replace";

    /** RFC 6902 {@code remove} operation verb. */
    private static final String OP_REMOVE = "remove";

    /** Fragment joining the op verb to the two-segment pointer. */
    private static final String PATH_PREFIX = "\",\"path\":\"/";

    /** Path segment separator between the embeddable and its nested list. */
    private static final String SEGMENT = "/";

    /** Fragment joining a pointer to an unquoted (array) value. */
    private static final String VALUE_ARRAY = "\",\"value\":";

    /** Fragment joining a pointer to a quoted (scalar) value. */
    private static final String VALUE_SCALAR = "\",\"value\":\"";

    /** Closing fragment of an operation with an unquoted value. */
    private static final String CLOSE_RAW = "}]";

    /** Closing fragment of an operation with a trailing quoted value. */
    private static final String CLOSE_QUOTED = "\"}]";

    /** Merge Patch fragment opening a nested object value for a sub-field. */
    private static final String MERGE_NEST = "\":{\"";

    private NestedCollectionPatchBodies() {

        // Not instantiable
    }

    /**
     * Builds a JSON Patch {@code add} of the whole nested list.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @param  values   the element list to add.
     * @return          the RFC 6902 wire body.
     */
    static String addWholeList(final String field, final String subField, final List<String> values) {

        return OP_PREFIX
            + OP_ADD
            + PATH_PREFIX
            + field
            + SEGMENT
            + subField
            + VALUE_ARRAY
            + jsonArray(values)
            + CLOSE_RAW;
    }

    /**
     * Builds a JSON Patch {@code replace} of the whole nested list.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @param  values   the replacement element list.
     * @return          the RFC 6902 wire body.
     */
    static String replaceWholeList(final String field, final String subField, final List<String> values) {

        return OP_PREFIX
            + OP_REPLACE
            + PATH_PREFIX
            + field
            + SEGMENT
            + subField
            + VALUE_ARRAY
            + jsonArray(values)
            + CLOSE_RAW;
    }

    /**
     * Builds a JSON Patch {@code remove} of the whole nested list.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @return          the RFC 6902 wire body.
     */
    static String removeWholeList(final String field, final String subField) {

        return OP_PREFIX + OP_REMOVE + PATH_PREFIX + field + SEGMENT + subField + CLOSE_QUOTED;
    }

    /**
     * Builds a JSON Patch {@code add} of one element at an index.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @param  index    the RFC 6901 array index (or {@code -}).
     * @param  value    the element value.
     * @return          the RFC 6902 wire body.
     */
    static String addElement(final String field, final String subField, final String index, final String value) {

        return OP_PREFIX
            + OP_ADD
            + PATH_PREFIX
            + field
            + SEGMENT
            + subField
            + SEGMENT
            + index
            + VALUE_SCALAR
            + value
            + CLOSE_QUOTED;
    }

    /**
     * Builds a JSON Patch {@code replace} of one element at an index.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @param  index    the RFC 6901 array index.
     * @param  value    the replacement value.
     * @return          the RFC 6902 wire body.
     */
    static String replaceElement(final String field, final String subField, final String index, final String value) {

        return OP_PREFIX
            + OP_REPLACE
            + PATH_PREFIX
            + field
            + SEGMENT
            + subField
            + SEGMENT
            + index
            + VALUE_SCALAR
            + value
            + CLOSE_QUOTED;
    }

    /**
     * Builds a JSON Patch {@code remove} of one element at an index.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @param  index    the RFC 6901 array index.
     * @return          the RFC 6902 wire body.
     */
    static String removeElement(final String field, final String subField, final String index) {

        return OP_PREFIX + OP_REMOVE + PATH_PREFIX + field + SEGMENT + subField + SEGMENT + index + CLOSE_QUOTED;
    }

    /**
     * Builds a JSON Patch {@code replace} targeting a sub-path under a
     * scalar list element — an invalid descent the framework rejects.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @return          the RFC 6902 wire body.
     */
    static String replaceScalarSubPath(final String field, final String subField) {

        return OP_PREFIX
            + OP_REPLACE
            + PATH_PREFIX
            + field
            + SEGMENT
            + subField
            + "/0/foo"
            + VALUE_SCALAR
            + "bar"
            + CLOSE_QUOTED;
    }

    /**
     * Builds a JSON Patch wholesale {@code replace} with a scalar
     * (non-array) value — rejected for a list target.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @return          the RFC 6902 wire body.
     */
    static String replaceWholeListWithScalar(final String field, final String subField) {

        return OP_PREFIX
            + OP_REPLACE
            + PATH_PREFIX
            + field
            + SEGMENT
            + subField
            + VALUE_SCALAR
            + "not-an-array"
            + CLOSE_QUOTED;
    }

    /**
     * Builds a Merge Patch wholesale replacement of the nested list.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @param  values   the replacement element list.
     * @return          the RFC 7396 wire body.
     */
    static String mergeWholeList(final String field, final String subField, final List<String> values) {

        return "{\"" + field + MERGE_NEST + subField + "\":" + jsonArray(values) + "}}";
    }

    /**
     * Builds a Merge Patch clearing the nested list with an explicit
     * {@code null}.
     *
     * @param  field    the embeddable field name.
     * @param  subField the nested list sub-field name.
     * @return          the RFC 7396 wire body.
     */
    static String mergeNullList(final String field, final String subField) {

        return "{\"" + field + MERGE_NEST + subField + "\":null}}";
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
