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

package dev.daymor.ultimanexus.jvm.application.contract.changefeed;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link ChangeFeedRequest} verifying the type-wide and
 * single-id scopes and the {@code matches} predicate.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChangeFeedRequestTest {

    /** A sample entity type. */
    private static final String ORDER = "Order";

    /** A sample tenant. */
    private static final String TENANT = "acme";

    /** A sample entity id. */
    private static final String ID = "42";

    /** A subscriber. */
    private static final String ALICE = "alice";

    /** A third subject. */
    private static final String CAROL = "carol";

    /** Another subject. */
    private static final String BOB = "bob";

    @Test
    void shouldMatchAnyRowWhenTypeWide() {

        final ChangeFeedRequest request = ChangeFeedRequest.ofType(ORDER, TENANT);

        assertThat(request.matches(ChangeEvent.of(ORDER, ID, EventType.CREATED))).isTrue();
        assertThat(request.matches(ChangeEvent.of(ORDER, "99", EventType.UPDATED))).isTrue();
    }

    @Test
    void shouldMatchOnlyTheFollowedRowWhenSingleId() {

        final ChangeFeedRequest request = ChangeFeedRequest.ofId(ORDER, ID, TENANT);

        assertThat(request.matches(ChangeEvent.of(ORDER, ID, EventType.UPDATED))).isTrue();
        assertThat(request.matches(ChangeEvent.of(ORDER, "99", EventType.UPDATED))).isFalse();
    }

    @Test
    void shouldNotMatchAnotherEntityType() {

        final ChangeFeedRequest request = ChangeFeedRequest.ofType(ORDER, TENANT);

        assertThat(request.matches(ChangeEvent.of("Invoice", ID, EventType.CREATED))).isFalse();
    }

    @Test
    void shouldRejectNullEntityType() {

        assertThatNullPointerException().isThrownBy(() -> ChangeFeedRequest.ofType(null, TENANT))
            .withMessage("entityType");
    }

    @Test
    void shouldRejectNullIdOnSingleRowRequest() {

        assertThatNullPointerException().isThrownBy(() -> ChangeFeedRequest.ofId(ORDER, null, TENANT))
            .withMessage("entityId");
    }

    @Test
    void shouldPermitEveryAudienceWhenNotNarrowedToAnOwner() {

        final ChangeFeedRequest request = ChangeFeedRequest.ofType(ORDER, TENANT);

        assertThat(request.permits(ChangeAudience.owned(ALICE, false))).isTrue();
        assertThat(request.permits(ChangeAudience.shared())).isTrue();
        assertThat(request.permits(ChangeAudience.unresolved())).isTrue();
    }

    @Test
    void shouldPermitOnlyTheSubscribersOwnRowsWhenNarrowedToAnOwner() {

        final ChangeFeedRequest request
            = ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(OwnershipScope.ownedOnly(ALICE));

        assertThat(request.permits(ChangeAudience.owned(ALICE, false))).isTrue();
        assertThat(request.permits(ChangeAudience.owned(BOB, false))).isFalse();
        assertThat(request.permits(ChangeAudience.shared())).isFalse();
    }

    @Test
    void shouldPermitSharedRowsOnlyWhenTheScopeIncludesThem() {

        final ChangeFeedRequest request
            = ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(OwnershipScope.ownedAndShared(ALICE));

        assertThat(request.permits(ChangeAudience.shared())).isTrue();
        assertThat(request.permits(ChangeAudience.owned(BOB, false))).isFalse();
    }

    @Test
    void shouldPermitAnotherSubjectsPublishedRowOnlyWhenTheScopeIncludesPublished() {

        final ChangeFeedRequest plain
            = ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(OwnershipScope.ownedOnly(ALICE));
        final ChangeFeedRequest withPublished
            = ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(OwnershipScope.ownedOnly(ALICE).withPublished());

        assertThat(plain.permits(ChangeAudience.owned(BOB, true))).isFalse();
        assertThat(withPublished.permits(ChangeAudience.owned(BOB, true))).isTrue();
        assertThat(withPublished.permits(ChangeAudience.owned(BOB, false))).isFalse();
    }

    @Test
    void shouldPermitNothingToTheClosedScope() {

        final ChangeFeedRequest request
            = ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(OwnershipScope.closed());

        assertThat(request.permits(ChangeAudience.shared())).isFalse();
        assertThat(request.permits(ChangeAudience.owned(ALICE, true))).isFalse();
    }

    @Test
    void shouldNeverPermitUnresolvedAudienceToScopedSubscribers() {

        final ChangeFeedRequest request
            = ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(OwnershipScope.ownedAndShared(ALICE));

        assertThat(request.permits(ChangeAudience.unresolved())).isFalse();
    }

    @Test
    void shouldDeliverOneRowToItsSecondSubjectAndToNobodyElse() {

        final ChangeAudience share = ChangeAudience.owned(ALICE, false).withNamedSubjects(BOB, ID);
        final OwnershipScope bobs = OwnershipScope.ownedOnly(BOB).withParty();
        final OwnershipScope carols = OwnershipScope.ownedOnly(CAROL).withParty();

        assertThat(ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(bobs).permits(share)).isTrue();
        assertThat(ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(carols).permits(share)).isFalse();
        assertThat(ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(OwnershipScope.ownedOnly(BOB)).permits(share))
            .as("a scope that does not read second-subject rows")
            .isFalse();
    }

    @Test
    void shouldDeliverGrantedRowChangesToItsGranteeOnly() {

        final ChangeAudience row = ChangeAudience.owned(ALICE, false).withNamedSubjects(null, ID);
        final OwnershipScope grantee = OwnershipScope.ownedOnly(BOB).withGranted(java.util.List.of(ID));
        final OwnershipScope stranger = OwnershipScope.ownedOnly(CAROL);

        assertThat(ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(grantee).permits(row)).isTrue();
        assertThat(ChangeFeedRequest.ofType(ORDER, TENANT).withOwnership(stranger).permits(row)).isFalse();
        assertThat(ChangeFeedRequest.ofType(ORDER, TENANT)
            .withOwnership(grantee)
            .permits(ChangeAudience.owned(ALICE, false).withNamedSubjects(null, "other"))).isFalse();
    }

    @Test
    void shouldStopDeliveringAsSoonAsTheGrantIsRevoked() {

        final ChangeAudience row = ChangeAudience.owned(ALICE, false).withNamedSubjects(null, ID);
        final java.util.concurrent.atomic.AtomicReference<java.util.List<Object>> granted
            = new java.util.concurrent.atomic.AtomicReference<>(java.util.List.of(ID));
        final ChangeFeedRequest request = ChangeFeedRequest.ofType(ORDER, TENANT)
            .withOwnership(OwnershipScope.ownedOnly(BOB).withGranted(granted.get()))
            .withGrantRefresh(granted::get);

        assertThat(request.permits(row)).isTrue();

        granted.set(java.util.List.of());

        assertThat(request.permits(row)).isFalse();
    }
}
