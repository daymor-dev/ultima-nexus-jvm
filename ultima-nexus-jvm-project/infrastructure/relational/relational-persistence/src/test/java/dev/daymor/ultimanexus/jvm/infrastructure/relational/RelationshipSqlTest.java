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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RelationshipSql}: the statement of each kind quotes only generator-written names and binds
 * every value.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationshipSqlTest {

    /** The owner column of the join table and of the child rows. */
    private static final String ARTICLE_ID = "article_id";

    @Test
    void shouldSelectDistinctOwnersFromTheJoinTableByRelatedRow() {

        final RelationshipFilters.Relationship tags = new RelationshipFilters.Relationship("tags",
            RelationshipFilters.Kind.JOIN_TABLE, "article_tag", ARTICLE_ID, "tag_id");

        assertThat(RelationshipSql.ownerIds(tags))
            .isEqualTo("SELECT DISTINCT \"article_id\" FROM \"article_tag\" WHERE \"tag_id\" IN (:ids) LIMIT :limit");
    }

    @Test
    void shouldSelectDistinctOwnersTheChildRowsPointAt() {

        final RelationshipFilters.Relationship comments = inverse("comment");

        assertThat(RelationshipSql.ownerIds(comments)).isEqualTo("SELECT DISTINCT \"article_id\" FROM \"comment\""
            + " WHERE \"id\" IN (:ids) AND \"article_id\" IS NOT NULL LIMIT :limit");
    }

    @Test
    void shouldQuoteEmbeddedQuotesSoNameCannotEndTheIdentifier() {

        assertThat(RelationshipSql.ownerIds(inverse("c\"omment"))).contains("\"c\"\"omment\"");
    }

    @Test
    void shouldRefuseToOneRelationshipWhichTheOwnersRowAnswers() {

        final RelationshipFilters.Relationship company
            = new RelationshipFilters.Relationship("company", RelationshipFilters.Kind.TO_ONE, "", "", "");

        assertThatThrownBy(() -> RelationshipSql.ownerIds(company)).isInstanceOf(IllegalArgumentException.class);
    }

    private static RelationshipFilters.Relationship inverse(final String table) {

        return new RelationshipFilters.Relationship("comments", RelationshipFilters.Kind.INVERSE_KEY, table, ARTICLE_ID,
            "");
    }
}
