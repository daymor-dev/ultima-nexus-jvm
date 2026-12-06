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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeAudience;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Unit tests for {@link SinkChangeFeed} verifying broadcast fan-out,
 * per-scope filtering, single-id narrowing, and per-tenant routing.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SinkChangeFeedTest {

    /** A sample entity type. */
    private static final String ORDER = "Order";

    /** A sample entity id. */
    private static final String ID = "42";

    /** Milliseconds to wait when asserting no event arrives. */
    private static final long SETTLE_MILLIS = 50;

    /** A sample tenant identifier. */
    private static final String ACME = "acme";

    /** A subscriber. */
    private static final String ALICE = "alice";

    /** Another subscriber. */
    private static final String BOB = "bob";

    /** The second row of the scope test. */
    private static final String ROW_ONE = "row-1";

    /** The third row of the scope test. */
    private static final String ROW_TWO = "row-2";

    @Test
    void shouldCompleteOpenSubscriptionWhenFeedIsClosed() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final Flux<ChangeEvent> subscription = flux(feed, ChangeFeedRequest.ofType(ORDER, null));

        StepVerifier.create(subscription).then(feed::completeOpenSubscriptions).verifyComplete();
    }

    @Test
    void shouldServeNewSubscriptionWhenFeedWasClosedBefore() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        feed.completeOpenSubscriptions();
        final Flux<ChangeEvent> subscription = flux(feed, ChangeFeedRequest.ofType(ORDER, null));
        final ChangeEvent change = ChangeEvent.of(ORDER, ID, EventType.UPDATED);

        StepVerifier.create(subscription).then(() -> feed.publish(change)).expectNext(change).thenCancel().verify();
    }

    @Test
    void shouldDeliverMatchingChangeToSubscriber() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final Flux<ChangeEvent> subscription = flux(feed, ChangeFeedRequest.ofType(ORDER, null));
        final ChangeEvent change = ChangeEvent.of(ORDER, ID, EventType.CREATED);

        StepVerifier.create(subscription).then(() -> feed.publish(change)).expectNext(change).thenCancel().verify();
    }

    @Test
    void shouldNotDeliverAnotherEntityTypeToSubscriber() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final Flux<ChangeEvent> subscription = flux(feed, ChangeFeedRequest.ofType(ORDER, null));
        final ChangeEvent matching = ChangeEvent.of(ORDER, ID, EventType.CREATED);

        StepVerifier.create(subscription)
            .then(() -> feed.publish(ChangeEvent.of("Invoice", ID, EventType.CREATED)))
            .then(() -> feed.publish(matching))
            .expectNext(matching)
            .thenCancel()
            .verify();
    }

    @Test
    void shouldNarrowToTheFollowedRowWhenSingleId() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final Flux<ChangeEvent> subscription = flux(feed, ChangeFeedRequest.ofId(ORDER, ID, null));
        final ChangeEvent followed = ChangeEvent.of(ORDER, ID, EventType.UPDATED);

        StepVerifier.create(subscription)
            .then(() -> feed.publish(ChangeEvent.of(ORDER, "99", EventType.UPDATED)))
            .then(() -> feed.publish(followed))
            .expectNext(followed)
            .thenCancel()
            .verify();
    }

    @Test
    void shouldRouteChangeOnlyToTheOwningTenantWhenTenantScoped() {

        final SinkChangeFeed feed = new SinkChangeFeed(new FixedTenant(ACME));
        final Flux<ChangeEvent> acme = flux(feed, ChangeFeedRequest.ofType(ORDER, ACME));
        final ChangeEvent change = ChangeEvent.of(ORDER, ID, EventType.CREATED);

        StepVerifier.create(acme).then(() -> feed.publish(change)).expectNext(change).thenCancel().verify();
    }

    @Test
    void shouldNotRouteChangeToAnotherTenant() {

        final SinkChangeFeed feed = new SinkChangeFeed(new FixedTenant(ACME));
        final Flux<ChangeEvent> other = flux(feed, ChangeFeedRequest.ofType(ORDER, "globex"));

        StepVerifier.create(other)
            .then(() -> feed.publish(ChangeEvent.of(ORDER, ID, EventType.CREATED)))
            .expectNoEvent(Duration.ofMillis(SETTLE_MILLIS))
            .thenCancel()
            .verify();
    }

    @Test
    void shouldDeliverOnlyTheSubscribersOwnRowsOfAnOwnedEntity() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final ChangeFeedRequest alice
            = ChangeFeedRequest.ofType(ORDER, null).withOwnership(OwnershipScope.ownedOnly(ALICE));
        final ChangeEvent bobs = ChangeEvent.of(ORDER, ROW_ONE, EventType.CREATED);
        final ChangeEvent alices = ChangeEvent.of(ORDER, ROW_TWO, EventType.CREATED);

        StepVerifier.create(flux(feed, alice))
            .then(() -> feed.publish(bobs, ChangeAudience.owned(BOB, false)))
            .then(() -> feed.publish(alices, ChangeAudience.owned(ALICE, false)))
            .expectNext(alices)
            .thenCancel()
            .verify();
    }

    @Test
    void shouldDeliverSharedRowToOwnedScopeThatIncludesSharedRows() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final ChangeFeedRequest alice
            = ChangeFeedRequest.ofType(ORDER, null).withOwnership(OwnershipScope.ownedAndShared(ALICE));
        final ChangeEvent common = ChangeEvent.of(ORDER, ROW_ONE, EventType.UPDATED);

        StepVerifier.create(flux(feed, alice))
            .then(() -> feed.publish(common, ChangeAudience.shared()))
            .expectNext(common)
            .thenCancel()
            .verify();
    }

    @Test
    void shouldStillDeliverEveryRowToInProcessSubscriberWithoutScope() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final ChangeEvent bobs = ChangeEvent.of(ORDER, ROW_ONE, EventType.CREATED);

        StepVerifier.create(flux(feed, ChangeFeedRequest.ofType(ORDER, null)))
            .then(() -> feed.publish(bobs, ChangeAudience.owned(BOB, false)))
            .expectNext(bobs)
            .thenCancel()
            .verify();
    }

    private static Flux<ChangeEvent> flux(final SinkChangeFeed feed, final ChangeFeedRequest request) {

        return JdkFlowAdapter.flowPublisherToFlux(feed.subscribe(request));
    }

    /**
     * A tenant context fixed to one identifier, standing in for the
     * request-scoped tenant a publish reads.
     *
     * @param  tenant the fixed tenant identifier.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    private record FixedTenant(String tenant) implements TenantContext {

        @Override
        public void set(final Object newTenant) {

            // Fixed — the test tenant never changes.
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.of(tenant);
        }

        @Override
        public void clear() {

            // Fixed — nothing to clear.
        }
    }
}
