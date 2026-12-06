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

package dev.daymor.ultimanexus.jvm.application.contract.resilience;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SemaphoreResilienceGate} covering admission, load
 * shedding under saturation, permit release, and the call-timeout budget.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SemaphoreResilienceGateTest {

    /** The policy name used across the tests. */
    private static final String STRICT = "strict";

    /** The result returned by the guarded operation. */
    private static final String RESULT = "ok";

    /** How long a latch may wait before the test is considered stuck. */
    private static final int LATCH_TIMEOUT_SECONDS = 5;

    /** A call timeout long enough never to trigger. */
    private static final Duration GENEROUS_BUDGET = Duration.ofSeconds(30);

    /** The gate under test. */
    private final SemaphoreResilienceGate gate = new SemaphoreResilienceGate();

    @Test
    void shouldRunTheOperationWhenThePermitIsAvailable() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);

        final String result = gate.call(policy, () -> RESULT);

        assertThat(result).isEqualTo(RESULT);
    }

    @Test
    void shouldRunTheOperationWhenThePolicyIsUnbounded() {

        final String result = gate.call(ResiliencePolicy.inert(), () -> RESULT);

        assertThat(result).isEqualTo(RESULT);
    }

    @Test
    void shouldShedTheCallWhenNoPermitBecomesAvailable() throws InterruptedException {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, GENEROUS_BUDGET);
        final CountDownLatch occupied = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final Thread holder = occupyThePermit(policy, occupied, release);

        try {

            assertThat(occupied.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> gate.call(policy, () -> RESULT)).isInstanceOf(OperationOverloadedException.class)
                .extracting(shed -> ((OperationOverloadedException) shed).getPolicyName())
                .isEqualTo(STRICT);
        } finally {

            release.countDown();
            holder.join();
        }
    }

    @Test
    void shouldAdmitAgainAfterTheOccupyingCallReleasesItsPermit() throws InterruptedException {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, GENEROUS_BUDGET);
        final CountDownLatch occupied = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final Thread holder = occupyThePermit(policy, occupied, release);
        assertThat(occupied.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        release.countDown();
        holder.join();

        final String result = gate.call(policy, () -> RESULT);

        assertThat(result).isEqualTo(RESULT);
    }

    @Test
    void shouldReleaseThePermitWhenTheOperationFails() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);

        assertThatThrownBy(() -> gate.call(policy, () -> {

            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(gate.call(policy, () -> RESULT)).isEqualTo(RESULT);
    }

    @Test
    void shouldWaitForThePermitUpToTheAcquireTimeout() throws InterruptedException {

        final ResiliencePolicy policy
            = new ResiliencePolicy(STRICT, 1, Duration.ofSeconds(LATCH_TIMEOUT_SECONDS), GENEROUS_BUDGET);
        final CountDownLatch occupied = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final Thread holder = occupyThePermit(policy, occupied, release);
        assertThat(occupied.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        final Thread releaser = Thread.ofVirtual().start(release::countDown);

        final String result = gate.call(policy, () -> RESULT);

        assertThat(result).isEqualTo(RESULT);
        releaser.join();
        holder.join();
    }

    @Test
    void shouldRaiseTimedOutWhenTheCallOutrunsItsBudget() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ofNanos(1));

        assertThatThrownBy(() -> gate.call(policy, SemaphoreResilienceGateTest::slowly))
            .isInstanceOf(OperationTimedOutException.class)
            .extracting(timedOut -> ((OperationTimedOutException) timedOut).getPolicyName())
            .isEqualTo(STRICT);
    }

    @Test
    void shouldKeepPermitsSeparatePerPolicyName() throws InterruptedException {

        final ResiliencePolicy busy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, GENEROUS_BUDGET);
        final ResiliencePolicy other = new ResiliencePolicy("lenient", 1, Duration.ZERO, GENEROUS_BUDGET);
        final CountDownLatch occupied = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final Thread holder = occupyThePermit(busy, occupied, release);

        try {

            assertThat(occupied.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

            assertThat(gate.call(other, () -> RESULT)).isEqualTo(RESULT);
        } finally {

            release.countDown();
            holder.join();
        }
    }

    @Test
    void shouldAdmitOnlyUpToTheConcurrencyBound() throws InterruptedException {

        final int bound = 2;
        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, bound, Duration.ZERO, GENEROUS_BUDGET);
        final CountDownLatch admitted = new CountDownLatch(bound);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicInteger shed = new AtomicInteger();
        final Thread first = occupyThePermit(policy, admitted, release);
        final Thread second = occupyThePermit(policy, admitted, release);

        try {

            assertThat(admitted.await(LATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();

            try {

                gate.call(policy, () -> RESULT);
            } catch (final OperationOverloadedException e) {

                shed.incrementAndGet();
            }
            assertThat(shed).hasValue(1);
        } finally {

            release.countDown();
            first.join();
            second.join();
        }
    }

    private Thread occupyThePermit(
        final ResiliencePolicy policy, final CountDownLatch occupied, final CountDownLatch release) {

        return Thread.ofVirtual().start(new PermitHolder(gate, policy, occupied, release));
    }

    private static String slowly() {

        try {

            Thread.sleep(1);
        } catch (final InterruptedException e) {

            Thread.currentThread().interrupt();
        }
        return RESULT;
    }

    private static void awaitQuietly(final CountDownLatch latch) {

        try {

            latch.await();
        } catch (final InterruptedException e) {

            Thread.currentThread().interrupt();
        }
    }

    /**
     * Holds one permit until released, so a test can saturate the bulkhead and
     * observe what the gate does with the next call.
     *
     * @param  gate     the gate under test.
     * @param  policy   the policy whose permit is held.
     * @param  occupied counted down once the permit is held.
     * @param  release  waited on until the test releases the permit.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    private record PermitHolder(
        SemaphoreResilienceGate gate, ResiliencePolicy policy, CountDownLatch occupied, CountDownLatch release)
        implements Runnable {

        @Override
        public void run() {

            gate.call(policy, this::holdUntilReleased);
        }

        private String holdUntilReleased() {

            occupied.countDown();
            awaitQuietly(release);
            return RESULT;
        }
    }
}
