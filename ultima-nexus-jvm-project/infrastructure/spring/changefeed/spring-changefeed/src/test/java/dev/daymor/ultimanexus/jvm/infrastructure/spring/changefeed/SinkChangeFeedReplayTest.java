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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeAudience;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChange;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for the sequence numbers and the replay buffer of
 * {@link SinkChangeFeed}: numbering, resuming after a position, the resync
 * answer for a position that cannot be replayed, and replay narrowed to the
 * subscriber's scope.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SinkChangeFeedReplayTest {

    /** A sample entity type. */
    private static final String ORDER = "Order";

    /** A sample entity id. */
    private static final String ID = "42";

    /** A subscriber. */
    private static final String ALICE = "alice";

    /** Another subscriber. */
    private static final String BOB = "bob";

    /** A change published after a subscription opened. */
    private static final String LIVE = "live";

    /** The first row of the scope test. */
    private static final String ROW_ZERO = "row-0";

    /** The second row of the scope test. */
    private static final String ROW_ONE = "row-1";

    /** The third row of the scope test. */
    private static final String ROW_TWO = "row-2";

    @Test
    void shouldNumberChangesInStrictlyIncreasingOrder() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final List<SequencedChange> seen = new ArrayList<>();

        StepVerifier.create(sequenced(feed, null))
            .then(() -> publishThree(feed))
            .consumeNextWith(seen::add)
            .consumeNextWith(seen::add)
            .consumeNextWith(seen::add)
            .thenCancel()
            .verify();

        assertThat(seen).extracting(SequencedChange::sequence).isSorted().doesNotHaveDuplicates();
    }

    @Test
    void shouldReplayWhatTheSubscriberMissedThenContinueLive() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final List<SequencedChange> seen = new ArrayList<>();
        StepVerifier.create(sequenced(feed, null))
            .then(() -> publishThree(feed))
            .consumeNextWith(seen::add)
            .consumeNextWith(seen::add)
            .consumeNextWith(seen::add)
            .thenCancel()
            .verify();
        final long afterFirst = seen.getFirst().sequence();
        final ChangeEvent live = ChangeEvent.of(ORDER, LIVE, EventType.UPDATED);

        StepVerifier.create(sequenced(feed, afterFirst))
            .expectNext(seen.get(1))
            .expectNext(seen.get(2))
            .then(() -> feed.publish(live))
            .assertNext(item -> assertThat(item.event()).isEqualTo(live))
            .thenCancel()
            .verify();
    }

    @Test
    void shouldReplayNothingToFreshSubscribers() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        publishThree(feed);
        final ChangeEvent live = ChangeEvent.of(ORDER, LIVE, EventType.UPDATED);

        StepVerifier.create(sequenced(feed, null))
            .then(() -> feed.publish(live))
            .assertNext(item -> assertThat(item.event()).isEqualTo(live))
            .thenCancel()
            .verify();
    }

    @Test
    void shouldAnswerPositionOlderThanTheBufferWithResyncThenGoLive() {

        final SinkChangeFeed feed = new SinkChangeFeed(null, 2);
        final List<SequencedChange> seen = new ArrayList<>();
        StepVerifier.create(sequenced(feed, null))
            .then(() -> publishThree(feed))
            .consumeNextWith(seen::add)
            .consumeNextWith(seen::add)
            .consumeNextWith(seen::add)
            .thenCancel()
            .verify();
        final long head = seen.getLast().sequence();
        final long tooOld = seen.getFirst().sequence() - 1;
        final ChangeEvent live = ChangeEvent.of(ORDER, LIVE, EventType.UPDATED);

        StepVerifier.create(sequenced(feed, tooOld)).assertNext(item -> {

            assertThat(item.resync()).isTrue();
            assertThat(item.sequence()).isEqualTo(head);
        })
            .then(() -> feed.publish(live))
            .assertNext(item -> assertThat(item.event()).isEqualTo(live))
            .thenCancel()
            .verify();
    }

    @Test
    void shouldAnswerPositionFromAnotherRunWithResync() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);

        StepVerifier.create(sequenced(feed, Long.MAX_VALUE))
            .assertNext(item -> assertThat(item.resync()).isTrue())
            .thenCancel()
            .verify();
    }

    @Test
    void shouldAnswerPositionBeforeTheFeedWasClosedWithResync() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final List<SequencedChange> seen = new ArrayList<>();
        StepVerifier.create(sequenced(feed, null))
            .then(() -> feed.publish(ChangeEvent.of(ORDER, ID, EventType.CREATED)))
            .consumeNextWith(seen::add)
            .thenCancel()
            .verify();
        feed.completeOpenSubscriptions();

        StepVerifier.create(sequenced(feed, seen.getFirst().sequence() - 1))
            .assertNext(item -> assertThat(item.resync()).isTrue())
            .thenCancel()
            .verify();
    }

    @Test
    void shouldReplayOnlyTheRowsTheSubscribersScopeMayRead() {

        final SinkChangeFeed feed = new SinkChangeFeed(null);
        final ChangeFeedRequest alice
            = ChangeFeedRequest.ofType(ORDER, null).withOwnership(OwnershipScope.ownedOnly(ALICE));
        final List<SequencedChange> seen = new ArrayList<>();
        StepVerifier.create(sequenced(feed, ChangeFeedRequest.ofType(ORDER, null), null)).then(() -> {

            feed.publish(ChangeEvent.of(ORDER, ROW_ZERO, EventType.CREATED), ChangeAudience.owned(ALICE, false));
            feed.publish(ChangeEvent.of(ORDER, ROW_ONE, EventType.CREATED), ChangeAudience.owned(BOB, false));
            feed.publish(ChangeEvent.of(ORDER, ROW_TWO, EventType.CREATED), ChangeAudience.owned(ALICE, false));
        }).consumeNextWith(seen::add).consumeNextWith(seen::add).consumeNextWith(seen::add).thenCancel().verify();

        StepVerifier.create(sequenced(feed, alice, seen.getFirst().sequence() - 1))
            .assertNext(item -> assertThat(item.event().entityId()).isEqualTo(ROW_ZERO))
            .assertNext(item -> assertThat(item.event().entityId()).isEqualTo(ROW_TWO))
            .thenCancel()
            .verify();
    }

    @Test
    void shouldRejectReplayBufferSmallerThanOne() {

        assertThatIllegalArgumentException().isThrownBy(() -> new SinkChangeFeed(null, 0));
    }

    private static void publishThree(final SinkChangeFeed feed) {

        feed.publish(ChangeEvent.of(ORDER, ROW_ONE, EventType.CREATED));
        feed.publish(ChangeEvent.of(ORDER, ROW_TWO, EventType.UPDATED));
        feed.publish(ChangeEvent.of(ORDER, "3", EventType.DELETED));
    }

    private static Flux<SequencedChange> sequenced(final SinkChangeFeed feed, final @Nullable Long last) {

        return sequenced(feed, ChangeFeedRequest.ofType(ORDER, null), last);
    }

    private static Flux<SequencedChange> sequenced(
        final SinkChangeFeed feed, final ChangeFeedRequest request, final @Nullable Long last) {

        return JdkFlowAdapter.flowPublisherToFlux(feed.subscribeSequenced(request, last));
    }
}
