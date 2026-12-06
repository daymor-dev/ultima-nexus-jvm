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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TableShape}: the clauses a table's creation holds, the key identifying each, the
 * difference from what a lock records, and the subset a recorded clause list names.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TableShapeTest {

    /** The id column's clause. */
    private static final String ID = "id uuid not null";

    /** The title column's name. */
    private static final String TITLE_COLUMN = "title";

    /** The rating column's name. */
    private static final String RATING_COLUMN = "rating";

    /** The title column's clause. */
    private static final String TITLE = "title varchar not null";

    /** The title column's clause before it became required. */
    private static final String OPTIONAL_TITLE = "title varchar";

    /** The rating column's clause. */
    private static final String RATING = "rating integer";

    /** The primary key's clause. */
    private static final String PRIMARY_KEY = "PRIMARY KEY (id)";

    /** The unique constraint's clause. */
    private static final String UNIQUE = "CONSTRAINT uk_track_title UNIQUE (title)";

    /** The check's clause. */
    private static final String CHECK = "CHECK (rating > 0)";

    /** The index's clause. */
    private static final String INDEX = "INDEX idx_track_rating (rating)";

    /** A column the table no longer has. */
    private static final String DURATION = "duration integer";

    /** An unnamed check, identified by its whole definition. */
    private static final String UNNAMED_CHECK = "CHECK (a > 0)";

    /** The key of a column named title. */
    private static final String TITLE_KEY = "COLUMN title";

    /** The key of an index named idx_a. */
    private static final String INDEX_KEY = "INDEX idx_a";

    @Test
    void shouldListClausesInCreationOrder() {

        final TableShape shape = TableShape.of(track(), List.of(new SpecialColumn("version", "bigint", false)),
            List.of(new RelationalMapping.Sequence("track_seq", 50)));

        assertThat(shape.clauses()).containsExactly("SEQUENCE track_seq INCREMENT BY 50", ID, TITLE, RATING,
            "version bigint not null", PRIMARY_KEY, UNIQUE, CHECK, INDEX);
    }

    @Test
    void shouldKeyEachElementByWhatIdentifiesIt() {

        final List<String> keys = List.of(TableShape.keyOf(TITLE), TableShape.keyOf(OPTIONAL_TITLE),
            TableShape.keyOf("UNIQUE INDEX idx_a (a) WHERE b"), TableShape.keyOf("INDEX idx_a (a)"),
            TableShape.keyOf("CONSTRAINT ck CHECK (a > 0)"), TableShape.keyOf(UNNAMED_CHECK));

        assertThat(keys).containsExactly(TITLE_KEY, TITLE_KEY, INDEX_KEY, INDEX_KEY, "CONSTRAINT ck", UNNAMED_CHECK);
    }

    @Test
    void shouldFindRemovedChangedAndAddedElements() {

        final TableShape shape = TableShape.of(track(), List.of(), List.of());

        final TableShape.Difference difference
            = shape.differenceFrom(List.of(ID, OPTIONAL_TITLE, DURATION, PRIMARY_KEY));

        assertThat(difference.removed()).containsExactly(DURATION);
        assertThat(difference.changed()).containsExactly(Map.entry(OPTIONAL_TITLE, TITLE));
        assertThat(difference.added()).containsExactly(RATING, UNIQUE, CHECK, INDEX);
    }

    @Test
    void shouldKeepRecordedElementsInRecordedOrder() {

        final TableShape shape = TableShape.of(track(), List.of(), List.of());

        final TableShape created = shape.restrictedTo(List.of(TITLE, ID, PRIMARY_KEY));

        assertThat(created.clauses()).containsExactly(TITLE, ID, PRIMARY_KEY);
        assertThat(created.table().indexes()).isEmpty();
    }

    @Test
    void shouldKeyQuotedIdentifierHoldingSpacesByItsWholeName() {

        assertThat(TableShape.keyOf("\"order date\" timestamptz")).isEqualTo("COLUMN \"order date\"");
        assertThat(TableShape.keyOf("INDEX \"my idx\" (a)")).isEqualTo("INDEX \"my idx\"");
        assertThat(TableShape.keyOf("CONSTRAINT \"uk a\" UNIQUE (a)")).isEqualTo("CONSTRAINT \"uk a\"");
    }

    @Test
    void shouldRecognizeUniqueConstraintsUniqueIndexesAndChecksAsRowConstraints() {

        assertThat(List.of(TableShape.isRowConstraint(UNIQUE), TableShape.isRowConstraint("UNIQUE (a, b)"),
            TableShape.isRowConstraint("UNIQUE INDEX uk_a (a)"), TableShape.isRowConstraint(CHECK),
            TableShape.isRowConstraint("CONSTRAINT \"chk a\" CHECK (a > 0)"), TableShape.isRowConstraint(INDEX),
            TableShape.isRowConstraint(TITLE), TableShape.isRowConstraint(PRIMARY_KEY)))
            .containsExactly(true, true, true, true, true, false, false, false);
    }

    @Test
    void shouldSplitOnlyAtTopLevelCommas() {

        final List<String> clauses = LockClauses.split("a numeric(19, 2), \"order\" varchar, CHECK (b IN ('x', 'y'))");

        assertThat(clauses).containsExactly("a numeric(19, 2)", "\"order\" varchar", "CHECK (b IN ('x', 'y'))");
    }

    private static SchemaModel track() {

        return new SchemaModel("Track", "track",
            List.of(new SchemaModel.Column("id", "uuid", false, true, false),
                new SchemaModel.Column(TITLE_COLUMN, "varchar", false, false, false),
                new SchemaModel.Column(RATING_COLUMN, "integer", true, false, false)),
            List.of(), List.of(),
            new SchemaModel.Shape(List.of(new SchemaModel.UniqueConstraint("uk_track_title", List.of(TITLE_COLUMN))),
                List.of(SchemaModel.Index.of("idx_track_rating", List.of(RATING_COLUMN))),
                List.of(new SchemaModel.Check("", "rating > 0"))));
    }
}
