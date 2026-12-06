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

import org.junit.jupiter.api.Test;
import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationalOwnershipCriteria}, asserting each rendered
 * {@link Criteria} by its string form.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalOwnershipCriteriaTest {

    /** The column holding the row's owner. */
    private static final String OWNER_COLUMN = "account_id";

    /** The column holding the published flag. */
    private static final String PUBLISHED_COLUMN = "shared";

    /** The subject the scopes under test belong to. */
    private static final String SUBJECT = "listener-a";

    /** Another subject's rows, which must never come back. */
    private static final String OTHER = "listener-b";

    /** The rendered predicate matching just the subject's own rows. */
    private static final String MINE = "account_id = 'listener-a'";

    /** The field the caller filters on. */
    private static final String NAME = "name";

    @Test
    void shouldMatchOnlyTheSubjectsRowsWhenSharedRowsAreExcluded() {

        final Criteria criteria
            = RelationalOwnershipCriteria.scoped(OwnershipScope.ownedOnly(SUBJECT), OWNER_COLUMN, "");

        assertThat(criteria.toString()).isEqualTo(MINE);
    }

    @Test
    void shouldAdmitSharedRowsAlongsideTheSubjectsOwnWhenTheyAreReadable() {

        final Criteria criteria
            = RelationalOwnershipCriteria.scoped(OwnershipScope.ownedAndShared(SUBJECT), OWNER_COLUMN, "");

        assertThat(criteria.toString()).isEqualTo("(account_id = 'listener-a' OR account_id IS NULL)");
    }

    @Test
    void shouldAdmitOnlySharedRowsWhenNoSubjectIsBound() {

        final Criteria criteria = RelationalOwnershipCriteria.scoped(OwnershipScope.sharedOnly(), OWNER_COLUMN, "");

        assertThat(criteria.toString()).isEqualTo("account_id IS NULL");
    }

    @Test
    void shouldMatchNoRowWhenTheScopeIsClosed() {

        final Criteria criteria = RelationalOwnershipCriteria.scoped(OwnershipScope.closed(), OWNER_COLUMN, "");

        // Unsatisfiable for every row including the unowned ones, which a bare IS NULL would admit.
        assertThat(criteria.toString()).isEqualTo("account_id IS NULL AND account_id IS NOT NULL");
    }

    @Test
    void shouldKeepTheOwnerConjunctOutsideTheCallerDisjunction() {

        final FilterRequest widened = FilterRequest.of(
            List.of(FilterCriterion.of(NAME, Operator.EQ, "workout"), FilterCriterion.of(NAME, Operator.EQ, "cardio")),
            true);
        final Criteria requested = RelationalCriteriaFactory.toCriteria(widened);

        final Criteria scoped
            = RelationalOwnershipCriteria.and(requested, OwnershipScope.ownedOnly(SUBJECT), OWNER_COLUMN, "");

        // The whole OR must sit inside the AND. Were the owner check appended as another
        // disjunct, every row matching either name would come back whoever owned it.
        assertThat(scoped.toString())
            .isEqualTo("(name = 'workout' OR (name = 'cardio')) AND (account_id = 'listener-a')")
            .doesNotContain(OTHER);
    }

    @Test
    void shouldReturnTheOwnerConjunctAloneWhenTheCallerAskedForNothing() {

        final Criteria scoped
            = RelationalOwnershipCriteria.and(RelationalCriteriaFactory.toCriteria(FilterRequest.empty()),
                OwnershipScope.ownedOnly(SUBJECT), OWNER_COLUMN, "");

        assertThat(scoped.toString()).isEqualTo(MINE);
    }

    @Test
    void shouldAdmitPublishedRowsAlongsideTheSubjectsOwnWhenTheScopeReadsThem() {

        final Criteria criteria = RelationalOwnershipCriteria.scoped(OwnershipScope.ownedOnly(SUBJECT).withPublished(),
            OWNER_COLUMN, PUBLISHED_COLUMN);

        assertThat(criteria.toString()).isEqualTo("(account_id = 'listener-a' OR shared IS TRUE)");
    }

    @Test
    void shouldAdmitOwnSharedAndPublishedRowsTogether() {

        final Criteria criteria = RelationalOwnershipCriteria
            .scoped(OwnershipScope.ownedAndShared(SUBJECT).withPublished(), OWNER_COLUMN, PUBLISHED_COLUMN);

        assertThat(criteria.toString())
            .isEqualTo("(account_id = 'listener-a' OR account_id IS NULL OR shared IS TRUE)");
    }

    @Test
    void shouldIgnoreThePublishedFlagWhenTheEntityDeclaresNone() {

        final Criteria criteria
            = RelationalOwnershipCriteria.scoped(OwnershipScope.ownedOnly(SUBJECT).withPublished(), OWNER_COLUMN, "");

        assertThat(criteria.toString()).isEqualTo(MINE);
    }

    @Test
    void shouldNotReadPublishedRowsThroughTheWritableScope() {

        final Criteria criteria = RelationalOwnershipCriteria
            .scoped(OwnershipScope.ownedOnly(SUBJECT).withPublished().writable(), OWNER_COLUMN, PUBLISHED_COLUMN);

        assertThat(criteria.toString()).isEqualTo(MINE);
    }

    @Test
    void shouldKeepThePublishedDisjunctionInsideTheCallerConjunct() {

        final Criteria scoped = RelationalOwnershipCriteria.and(
            RelationalCriteriaFactory
                .toCriteria(FilterRequest.of(List.of(FilterCriterion.of(NAME, Operator.EQ, "x")), false)),
            OwnershipScope.ownedOnly(SUBJECT).withPublished(), OWNER_COLUMN, PUBLISHED_COLUMN);

        assertThat(scoped.toString()).isEqualTo("(name = 'x') AND ((account_id = 'listener-a' OR shared IS TRUE))");
    }
}
