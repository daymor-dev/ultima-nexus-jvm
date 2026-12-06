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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.stream;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChange;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StreamEvents} verifying the wire format of a change
 * and of the resync signal, and how the {@code Last-Event-ID} header reaches
 * the feed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StreamEventsTest {

    /** The entity type the fixtures follow. */
    private static final String ORDER = "Order";

    /** The position a reconnecting client resumes from. */
    private static final long RESUME_FROM = 1_790_000_000_040L;

    /** A feed position. */
    private static final long SEQUENCE = 1_790_000_000_042L;

    @Test
    void shouldRenderChangeWithItsSequenceAsEventId() {

        final ChangeEvent change = ChangeEvent.of(ORDER, "9", EventType.UPDATED);
        final RecordingPort port = new RecordingPort(SequencedChange.of(SEQUENCE, change));

        StepVerifier.create(StreamEvents.serve(port, ChangeFeedRequest.ofType(ORDER, null), null)).assertNext(sse -> {

            assertThat(sse.id()).isEqualTo(String.valueOf(SEQUENCE));
            assertThat(sse.event()).isEqualTo("updated");
            assertThat(sse.data()).isEqualTo(change);
        }).verifyComplete();
    }

    @Test
    void shouldRenderResyncWithTheFeedHeadAndTheReason() {

        final RecordingPort port = new RecordingPort(SequencedChange.resync(SEQUENCE));

        StepVerifier.create(StreamEvents.serve(port, ChangeFeedRequest.ofType(ORDER, null), null)).assertNext(sse -> {

            assertThat(sse.event()).isEqualTo(StreamEvents.RESYNC_EVENT);
            assertThat(sse.id()).isEqualTo(String.valueOf(SEQUENCE));
            assertThat(sse.data()).isEqualTo(new StreamResync(SEQUENCE, StreamResync.REASON));
        }).verifyComplete();
    }

    @Test
    void shouldResumeFromTheSequenceTheClientSent() {

        final RecordingPort port = new RecordingPort();

        StepVerifier
            .create(StreamEvents.serve(port, ChangeFeedRequest.ofType(ORDER, null), String.valueOf(RESUME_FROM)))
            .verifyComplete();

        assertThat(port.asked).containsExactly(RESUME_FROM);
    }

    @Test
    void shouldSubscribeFreshWhenThereIsNoLastEventId() {

        final RecordingPort port = new RecordingPort();

        StepVerifier.create(StreamEvents.serve(port, ChangeFeedRequest.ofType(ORDER, null), null)).verifyComplete();

        assertThat(port.asked).containsExactly((Long) null);
    }

    @Test
    void shouldAskForResyncWhenTheLastEventIdIsNoSequence() {

        final RecordingPort port = new RecordingPort();

        StepVerifier.create(StreamEvents.serve(port, ChangeFeedRequest.ofType(ORDER, null), "an-entity-id"))
            .verifyComplete();

        assertThat(port.asked).containsExactly(-1L);
    }

    /** A sequenced port delivering fixed items and recording the position it was asked to resume from. */
    private static final class RecordingPort implements SequencedChangeFeedPort {

        /** The positions subscribers asked to resume after. */
        private final List<@Nullable Long> asked = new ArrayList<>();

        /** The items every subscription delivers. */
        private final SequencedChange[] items;

        RecordingPort(final SequencedChange... delivered) {

            this.items = delivered.clone();
        }

        @Override
        public Flow.Publisher<SequencedChange> subscribeSequenced(
            final ChangeFeedRequest request, final @Nullable Long lastSequence) {

            asked.add(lastSequence);
            return JdkFlowAdapter.publisherToFlowPublisher(Flux.just(items));
        }

        @Override
        public Flow.Publisher<ChangeEvent> subscribe(final ChangeFeedRequest request) {

            return JdkFlowAdapter.publisherToFlowPublisher(Flux.empty());
        }
    }
}
