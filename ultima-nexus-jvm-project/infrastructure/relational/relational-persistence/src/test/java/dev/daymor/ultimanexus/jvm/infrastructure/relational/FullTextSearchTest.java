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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.RelationalMappingContext;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FullTextSearch}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FullTextSearchTest {

    /** The first id of the ranked fixtures. */
    private static final Long FIRST = 1L;

    /** The second id of the ranked fixtures. */
    private static final Long SECOND = 2L;

    /** A column and title. */
    private static final String TITLE = "title";

    /** A searched term. */
    private static final String TERM = "rocket";

    /** The mapped entity the statements are built for. */
    private RelationalPersistentEntity<?> entity;

    @BeforeEach
    void mapEntity() {

        entity = new RelationalMappingContext().getRequiredPersistentEntity(Note.class);
    }

    @Test
    void shouldBindTheTermAndSelectTheMappedIdsWhenBuildingTheStatement() {

        final String sql = FullTextSearch.matchingIdsSql(entity);

        assertThat(sql)
            .isEqualTo("SELECT \"id\" FROM \"note\" WHERE \"search_vector\" @@ plainto_tsquery('english', :term)");
    }

    @Test
    void shouldOrderByRankWhenRankOrderAsked() {

        final String sql = FullTextSearch.rankedMatchingIdsSql(entity);

        assertThat(sql).endsWith(" ORDER BY ts_rank(\"search_vector\", plainto_tsquery('english', :term)) DESC");
    }

    @Test
    void shouldLeaveCriteriaUntouchedWhenNoTerm() {

        final Criteria criteria = Criteria.where(TITLE).is("a");

        assertThat(FullTextSearch.restrictToMatches(criteria, null, List.of())).isSameAs(criteria);
    }

    @Test
    void shouldMatchNothingWhenTermMatchedNoRow() {

        final Criteria restricted = FullTextSearch.restrictToMatches(Criteria.empty(), TERM, List.of());

        assertThat(restricted.isEmpty()).isFalse();
        assertThat(restricted.toString()).contains("id IS NULL").contains("id IS NOT NULL");
    }

    @Test
    void shouldRestrictToMatchedIdsWhenTermMatchedRows() {

        final Criteria restricted = FullTextSearch.restrictToMatches(Criteria.empty(), TERM, List.of(FIRST));

        assertThat(restricted.toString()).contains("id IN");
    }

    @Test
    void shouldDetectRelevanceOrderWhenSearchRankKeyPresent() {

        assertThat(FullTextSearch.ranksByRelevance(Order.<Note>by(Sort.desc("_searchRank")))).isTrue();
        assertThat(FullTextSearch.ranksByRelevance(Order.<Note>by(Sort.asc(TITLE)))).isFalse();
    }

    @Test
    void shouldOrderRowsByRankedIdsWhenReordering() {

        final Note first = new Note(FIRST, TITLE);
        final Note second = new Note(SECOND, "b");

        final List<Note> ordered
            = FullTextSearch.orderByRelevance(List.of(first, second), List.of(SECOND, FIRST), entity);

        assertThat(ordered).containsExactly(second, first);
    }

    /**
     * A mapped fixture.
     *
     * @param id    the identifier.
     * @param title the title.
     */
    @Table("note")
    record Note(@Id Long id, String title) {}
}
