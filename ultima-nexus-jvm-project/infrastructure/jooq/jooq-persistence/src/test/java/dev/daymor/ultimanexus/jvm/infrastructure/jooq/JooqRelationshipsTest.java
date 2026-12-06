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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JooqRelationships}: a criterion reaching through a relationship is rendered as a condition on
 * the table's own foreign key or identifier, and a request reaching through none is rendered as it is.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqRelationshipsTest {

    /** A non-executing jOOQ context used only to render conditions to SQL. */
    private static final DSLContext DSL_CONTEXT = DSL.using(SQLDialect.POSTGRES);

    /** A table holding a to-one foreign key. */
    private static final Table<?> TRACK
        = DSL_CONTEXT.meta("create table track (id uuid, title varchar, album_id uuid)").getTables().get(0);

    /** A path reaching through the to-one relationship. */
    private static final String ALBUM_TITLE = "album.title";

    /** A leaf value of the related row. */
    private static final String BLUE = "Blue";

    /** A restriction every row satisfies. */
    private static final String ALWAYS = "1 = 1";

    /** The to-one relationship. */
    private static final String ALBUM = "album";

    /** A related row's identifier. */
    private static final UUID ALBUM_ID = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    /** The registered relationships and the lookups that resolve them. */
    private final JooqRelationships relationships
        = JooqRelationships.of(RelationshipFilters.builder().toOne(ALBUM).build(), RelationshipFilters.Lookups
            .of(Map.of(ALBUM, (filter, limit) -> List.of(ALBUM_ID)), (relationship, ids, limit) -> List.of()));

    @Test
    void shouldRenderPathThroughToOneAsTheForeignKeyOfTheRelatedRows() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(ALBUM_TITLE, Operator.EQ, BLUE));

        final Condition condition = relationships.condition(TRACK, request);

        assertThat(DSL_CONTEXT.renderInlined(condition))
            .isEqualTo("track.album_id in (cast('" + ALBUM_ID + "' as uuid))");
    }

    @Test
    void shouldRenderPathMatchingNothingAsConditionNoRowSatisfies() {

        final JooqRelationships none
            = JooqRelationships.of(RelationshipFilters.builder().toOne(ALBUM).build(), RelationshipFilters.Lookups
                .of(Map.of(ALBUM, (filter, limit) -> List.of()), (relationship, ids, limit) -> List.of()));

        final Condition condition
            = none.condition(TRACK, FilterRequest.of(FilterCriterion.of(ALBUM_TITLE, Operator.EQ, BLUE)));

        assertThat(DSL_CONTEXT.renderInlined(condition)).isEqualTo("track.id is null");
    }

    @Test
    void shouldRenderRequestReachingThroughNoRelationshipAsItIs() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of("title", Operator.EQ, BLUE));

        assertThat(DSL_CONTEXT.renderInlined(relationships.condition(TRACK, request)))
            .isEqualTo("track.title = 'Blue'");
    }

    @Test
    void shouldConjoinTheRestrictionToTheResolvedCondition() {

        final Condition condition = relationships.condition(TRACK,
            FilterRequest.of(FilterCriterion.of(ALBUM_TITLE, Operator.EQ, BLUE)), DSL.condition(ALWAYS));

        assertThat(DSL_CONTEXT.renderInlined(condition)).contains("track.album_id in").contains(ALWAYS);
    }
}
