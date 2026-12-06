/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests that a request thread is never held longer than the bound, whatever the service does.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BlockingTest {

    /** The bound of the tests. */
    private static final Duration BOUND = Duration.ofMillis(200);

    /** The most a test lets a call that should have given up take. */
    private static final Duration PATIENCE = Duration.ofSeconds(10);

    /** The value the services answer with. */
    private static final String VALUE = "value";

    /** What the tests wait for. */
    private static final String WHAT = "/sign-in";

    /** The waiter of the tests. */
    private final Blocking blocking = new Blocking(BOUND);

    @Test
    void shouldGiveUpOnServiceThatNeverAnswersAndNameWhatItWaitedFor() {

        final long started = System.nanoTime();

        assertThatThrownBy(() -> blocking.done(WHAT, ReactorFlow.toFlow(Mono.never())))
            .isInstanceOfSatisfying(CallBlockingException.class, timeout -> {

                assertThat(timeout.what()).isEqualTo(WHAT);
                assertThat(timeout.limit()).isEqualTo(BOUND);
            });
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(PATIENCE);
    }

    @Test
    void shouldGiveUpOnValueThatNeverComes() {

        assertThatThrownBy(() -> blocking.one(WHAT, ReactorFlow.toFlow(Mono.never())))
            .isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldGiveTheValueServiceAnswersWith() {

        assertThat(blocking.one(WHAT, ReactorFlow.toFlow(Mono.just(VALUE)))).isEqualTo(VALUE);
        assertThat(blocking.maybe(WHAT, ReactorFlow.toFlow(Mono.just(VALUE)))).contains(VALUE);
    }

    @Test
    void shouldSayEmptyWhenServiceCompletesWithNothingAndRefuseItWhereValueIsOwed() {

        assertThat(blocking.maybe(WHAT, ReactorFlow.toFlow(Mono.empty()))).isEqualTo(Optional.empty());
        assertThatThrownBy(() -> blocking.one(WHAT, ReactorFlow.toFlow(Mono.empty())))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(WHAT);
    }

    @Test
    void shouldPassOnWhatServiceFailsWithoutWrappingIt() {

        final IllegalArgumentException failure = new IllegalArgumentException("refused");

        assertThatThrownBy(() -> blocking.done(WHAT, ReactorFlow.toFlow(Mono.error(failure)))).isSameAs(failure);
    }

    @Test
    void shouldRefuseBoundThatIsNotPositive() {

        assertThatIllegalArgumentException().isThrownBy(() -> new Blocking(Duration.ZERO));
        assertThatIllegalArgumentException().isThrownBy(() -> new Blocking(Duration.ofSeconds(-1)));
    }
}
