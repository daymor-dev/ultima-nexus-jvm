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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BlockingPublishers}: nothing runs before a subscription, and the call's outcome is the
 * publisher's.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BlockingPublishersTest {

    /** What the failing call says. */
    private static final String DOWN = "down";

    /** How long a test waits for a publisher. */
    private static final Duration WAIT = Duration.ofSeconds(5);

    @Test
    void shouldRunNothingUntilSubscribed() {

        final AtomicInteger calls = new AtomicInteger();

        BlockingPublishers.call(calls::incrementAndGet);

        assertThat(calls).hasValue(0);
    }

    @Test
    void shouldRunTheCallOncePerSubscription() {

        final AtomicInteger calls = new AtomicInteger();

        final Integer first = ReactorFlow.toMono(BlockingPublishers.call(calls::incrementAndGet)).block(WAIT);

        assertThat(first).isEqualTo(1);
        assertThat(calls).hasValue(1);
    }

    @Test
    void shouldCompleteEmptyForNullResult() {

        assertThat(ReactorFlow.toMono(BlockingPublishers.<String>call(() -> null)).block(WAIT)).isNull();
    }

    @Test
    void shouldDeliverWhatTheCallThrowsAsError() {

        final Mono<String> failing = ReactorFlow.toMono(BlockingPublishers.<String>call(() -> {

            throw new IllegalStateException(DOWN);
        }));

        assertThatThrownBy(() -> failing.block(WAIT)).isInstanceOf(IllegalStateException.class).hasMessage(DOWN);
    }

    @Test
    void shouldCompleteAfterVoidCall() {

        final AtomicInteger calls = new AtomicInteger();

        ReactorFlow.toMono(BlockingPublishers.run(calls::incrementAndGet)).block(WAIT);

        assertThat(calls).hasValue(1);
    }
}
