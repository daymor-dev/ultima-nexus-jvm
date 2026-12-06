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

package dev.daymor.ultimanexus.jvm.test.functional.spring.graphql;

import java.util.List;
import java.util.UUID;

/**
 * Seeds, reads and removes the rows the filter and count suites assert
 * against.
 *
 * <p>
 * Every value carries a random token, so a test narrows on rows only it
 * wrote, whatever other suites have left in the shared database.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlFilterTest
 * @see    FTGraphQlCountTest
 * @since  0.9.0
 */
final class GraphQlFilterSeeding {

    /** The number of rows each test seeds. */
    static final long SEEDED_ROWS = 3L;

    /** Component-name suffix of the equality operator. */
    static final String EQ_SUFFIX = "Eq";

    /** Separates two criteria, or two list members, inside a filter literal. */
    static final String SEPARATOR = ", ";

    /** Opens a selection set. */
    private static final String OPEN_SELECTION = "{ ";

    /** Delimits a string value inside a filter literal. */
    private static final String QUOTE = "\"";

    /** The page size a filtered list is read with, far above what any filter here matches. */
    private static final int FILTERED_PAGE = 100;

    /** How many characters of a random identifier a seeded token keeps. */
    private static final int TOKEN_LENGTH = 6;

    private GraphQlFilterSeeding() {

        // Not instantiable
    }

    /**
     * Writes the three rows of one test.
     *
     * @param  harness the suite writing them.
     * @return         the seeded values and identifiers.
     */
    static GraphQlFilterDataset seed(final GraphQlFilterHarness harness) {

        final String prefix = "Gq" + token();
        final String other = "Ot" + token();
        final List<String> ids = List.of(row(harness, prefix + GraphQlFilterDataset.ALPHA_SUFFIX),
            row(harness, prefix + GraphQlFilterDataset.BETA_SUFFIX), row(harness, other));
        return new GraphQlFilterDataset(prefix, other, ids);
    }

    /**
     * Deletes the rows a test seeded, when the entity publishes a delete
     * mutation.
     *
     * @param harness the suite that wrote them.
     * @param dataset the seeded rows.
     */
    static void remove(final GraphQlFilterHarness harness, final GraphQlFilterDataset dataset) {

        dataset.ids().forEach(harness::deleteRow);
    }

    /**
     * Returns how many rows the list query answers under the given criteria.
     *
     * @param  harness  the suite reading them.
     * @param  criteria the filter input's fields.
     * @return          the number of rows listed.
     */
    static long listed(final GraphQlFilterHarness harness, final String criteria) {

        return harness.getGraphQlTester()
            .document(OPEN_SELECTION
                + harness.getListFieldName()
                + "(first: "
                + FILTERED_PAGE
                + ", filter: { "
                + criteria
                + " }) { edges { cursor } } }")
            .execute()
            .path(harness.getListFieldName() + ".edges[*].cursor")
            .entityList(String.class)
            .get()
            .size();
    }

    /**
     * Returns what the count query answers.
     *
     * @param  harness    the suite reading it.
     * @param  countField the count query's field name.
     * @param  arguments  the argument list, empty for an unfiltered count.
     * @return            the count.
     */
    static long count(final GraphQlFilterHarness harness, final String countField, final String arguments) {

        return harness.getGraphQlTester()
            .document(OPEN_SELECTION + countField + arguments + " }")
            .execute()
            .path(countField)
            .entity(Long.class)
            .get();
    }

    /**
     * Renders one filter criterion on the anchor field.
     *
     * @param  harness        the suite filtering.
     * @param  operatorSuffix the operator's component-name suffix.
     * @param  value          the compared value.
     * @return                the criterion literal.
     */
    static String criterion(final GraphQlFilterHarness harness, final String operatorSuffix, final String value) {

        return harness.getFilterField() + operatorSuffix + ": " + quoted(value);
    }

    /**
     * Renders a GraphQL string literal.
     *
     * @param  value the string's content.
     * @return       the quoted literal.
     */
    static String quoted(final String value) {

        return QUOTE + value + QUOTE;
    }

    private static String row(final GraphQlFilterHarness harness, final String value) {

        return harness.createRow(harness.graphQlSeedInput(value));
    }

    private static String token() {

        return UUID.randomUUID().toString().substring(0, TOKEN_LENGTH);
    }
}
