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

package dev.daymor.ultimanexus.jvm.application.contract.filter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RelationshipFilters}: which criteria are nested, what each kind of relationship becomes, the
 * empty and the bounded outcomes, and that the combination of the request survives the replacement.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationshipFiltersTest {

    /** A to-one relationship's name. */
    private static final String COMPANY = "company";

    /** A join-table relationship's name. */
    private static final String TAGS = "tags";

    /** An inverse relationship's name. */
    private static final String COMMENTS = "comments";

    /** A leaf of the related row. */
    private static final String NAME = "name";

    /** The identifier property. */
    private static final String ID = "id";

    /** A property of the owner's own row. */
    private static final String TITLE = "title";

    /** A nested path through the to-one. */
    private static final String COMPANY_NAME = "company.name";

    /** A nested path through the join table. */
    private static final String TAGS_LABEL = "tags.label";

    /** A value no related row has. */
    private static final String NONE = "none";

    /** A value the leaf is compared with. */
    private static final String ACME = "Acme";

    /** The foreign key of the to-one in a filter path. */
    private static final String COMPANY_ID = "company.id";

    /** The column of the join table and of the child rows naming the owner. */
    private static final String ARTICLE_ID = "article_id";

    /** A related row's identifier. */
    private static final int RELATED = 3;

    /** An owner's identifier. */
    private static final int OWNER = 10;

    /** Another owner's identifier. */
    private static final int OTHER_OWNER = 11;

    /** The registry under test. */
    private final RelationshipFilters filters = RelationshipFilters.builder()
        .toOne(COMPANY)
        .joinTable(TAGS, new RelationshipFilters.Link("article_tag", ARTICLE_ID, "tag_id"))
        .inverseKey(COMMENTS, "comment", ARTICLE_ID)
        .build();

    @Test
    void shouldFindNestedCriteriaOfRegisteredRelationshipsOnly() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(TITLE, Operator.EQ, "x"),
            FilterCriterion.of(COMPANY_NAME, Operator.STARTS_WITH, "Ac"),
            FilterCriterion.of("address.city", Operator.EQ, "Paris"), FilterCriterion.of(TAGS_LABEL, Operator.EQ, "a"));

        final List<RelationshipFilters.Nested> nested = filters.nested(request);

        assertThat(nested).extracting(RelationshipFilters.Nested::index).containsExactly(1, RELATED);
        assertThat(nested.get(0).related())
            .isEqualTo(FilterRequest.of(FilterCriterion.of(NAME, Operator.STARTS_WITH, "Ac")));
        assertThat(nested.get(1).relationship().kind()).isEqualTo(RelationshipFilters.Kind.JOIN_TABLE);
    }

    @Test
    void shouldLeaveTheForeignKeyOfToOneToTheRow() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(COMPANY_ID, Operator.EQ, RELATED));

        assertThat(filters.nested(request)).isEmpty();
    }

    @Test
    void shouldResolveToOneLeafToTheForeignKeyOfTheMatchingRows() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(COMPANY_NAME, Operator.EQ, ACME));
        final List<FilterRequest> asked = new ArrayList<>();

        final FilterRequest resolved = filters.resolve(request, lookups(asked, List.of(RELATED), List.of()));

        assertThat(resolved.criteria()).containsExactly(FilterCriterion.in(COMPANY_ID, Operator.IN, List.of(RELATED)));
        assertThat(asked).containsExactly(FilterRequest.of(FilterCriterion.of(NAME, Operator.EQ, ACME)));
    }

    @Test
    void shouldResolveJoinTableLeafToTheOwnersTheRowsAreLinkedTo() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(TAGS_LABEL, Operator.EQ, "a"));

        final FilterRequest resolved
            = filters.resolve(request, lookups(new ArrayList<>(), List.of(RELATED), List.of(OWNER, OTHER_OWNER)));

        assertThat(resolved.criteria())
            .containsExactly(FilterCriterion.in(ID, Operator.IN, List.of(OWNER, OTHER_OWNER)));
    }

    @Test
    void shouldResolveInverseLeafToTheOwnersTheRowsPointAt() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of("comments.text", Operator.CONTAINS, "a"));

        final FilterRequest resolved
            = filters.resolve(request, lookups(new ArrayList<>(), List.of(RELATED), List.of(OWNER)));

        assertThat(resolved.criteria()).containsExactly(FilterCriterion.in(ID, Operator.IN, List.of(OWNER)));
    }

    @Test
    void shouldReplacePathMatchingNothingByCriterionNoRowSatisfies() {

        final FilterRequest request = FilterRequest.any(FilterCriterion.of(TITLE, Operator.EQ, "x"),
            FilterCriterion.of(COMPANY_NAME, Operator.EQ, NONE));

        final FilterRequest resolved = filters.resolve(request, lookups(new ArrayList<>(), List.of(), List.of()));

        assertThat(resolved.combineWithOr()).isTrue();
        assertThat(resolved.criteria().get(1)).isEqualTo(FilterCriterion.of(ID, Operator.IS_NULL));
    }

    @Test
    void shouldNotLookUpOwnersWhenNoRelatedRowMatches() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(TAGS_LABEL, Operator.EQ, NONE));
        final RelationshipFilters.Lookups lookups = new RelationshipFilters.Lookups() {

            @Override
            public List<?> relatedIds(
                final RelationshipFilters.Relationship relationship, final FilterRequest related, final int limit) {

                return List.of();
            }

            @Override
            public List<?> ownerIds(
                final RelationshipFilters.Relationship relationship, final List<?> relatedIds, final int limit) {

                throw new AssertionError("no owner lookup expected");
            }
        };

        assertThat(filters.resolve(request, lookups).criteria())
            .containsExactly(FilterCriterion.of(ID, Operator.IS_NULL));
    }

    @Test
    void shouldReturnTheSameRequestWhenNothingIsNested() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(TITLE, Operator.EQ, "x"));

        assertThat(filters.resolve(request, lookups(new ArrayList<>(), List.of(), List.of()))).isSameAs(request);
    }

    @Test
    void shouldRefuseLookupMatchingMoreThanTheBound() {

        final List<Integer> tooMany = new ArrayList<>();

        for (int index = 0; index <= RelationshipFilters.MAX_ROWS; index++) {

            tooMany.add(index);
        }
        final FilterRequest request = FilterRequest.of(FilterCriterion.of(COMPANY_NAME, Operator.LIKE, "%"));
        final RelationshipFilters.Lookups lookups = lookups(new ArrayList<>(), tooMany, List.of());

        assertThatThrownBy(() -> filters.resolve(request, lookups)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(String.valueOf(RelationshipFilters.MAX_ROWS));
    }

    @Test
    void shouldAskTheLookupsForOneRowMoreThanTheBoundToDetectOverflow() {

        final List<Integer> limits = new ArrayList<>();
        final RelationshipFilters.Lookups lookups = new RelationshipFilters.Lookups() {

            @Override
            public List<?> relatedIds(
                final RelationshipFilters.Relationship relationship, final FilterRequest related, final int limit) {

                limits.add(limit);
                return List.of(RELATED);
            }

            @Override
            public List<?> ownerIds(
                final RelationshipFilters.Relationship relationship, final List<?> relatedIds, final int limit) {

                limits.add(limit);
                return List.of(OWNER);
            }
        };

        filters.resolve(FilterRequest.of(FilterCriterion.of(TAGS_LABEL, Operator.EQ, "a")), lookups);

        assertThat(limits).containsExactly(RelationshipFilters.MAX_ROWS + 1, RelationshipFilters.MAX_ROWS + 1);
    }

    @Test
    void shouldKeepTheCombinationAndTheOtherCriteriaWhenReplacing() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(TITLE, Operator.EQ, "x"),
            FilterCriterion.of(COMPANY_NAME, Operator.EQ, ACME));
        final FilterCriterion replacement = FilterCriterion.in(COMPANY_ID, Operator.IN, List.of(RELATED));

        final FilterRequest replaced = filters.replace(request, Map.of(1, replacement));

        assertThat(replaced.criteria()).containsExactly(request.criteria().get(0), replacement);
        assertThat(replaced.combineWithOr()).isFalse();
    }

    @Test
    void shouldRefuseSameRelationshipRegisteredTwice() {

        final RelationshipFilters.Builder builder = RelationshipFilters.builder().toOne(COMPANY);

        assertThatThrownBy(() -> builder.toOne(COMPANY)).isInstanceOf(IllegalArgumentException.class);
    }

    private static RelationshipFilters.Lookups lookups(
        final List<FilterRequest> asked, final List<?> related, final List<?> owners) {

        return new RelationshipFilters.Lookups() {

            @Override
            public List<?> relatedIds(
                final RelationshipFilters.Relationship relationship, final FilterRequest filter, final int limit) {

                asked.add(filter);
                return related;
            }

            @Override
            public List<?> ownerIds(
                final RelationshipFilters.Relationship relationship, final List<?> relatedIds, final int limit) {

                return owners;
            }
        };
    }
}
