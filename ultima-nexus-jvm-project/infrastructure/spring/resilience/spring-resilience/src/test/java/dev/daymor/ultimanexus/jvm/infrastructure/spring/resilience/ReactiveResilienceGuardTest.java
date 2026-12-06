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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationTimedOutException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveResilienceGuard} covering admission, the call
 * budget, and — most importantly — that a permit is returned when the pipeline
 * is cancelled or fails, so the bulkhead does not shrink over time.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveResilienceGuardTest {

    /** The policy name used across the tests. */
    private static final String STRICT = "strict";

    /** The value emitted by the guarded pipeline. */
    private static final String RESULT = "ok";

    /** A delay long enough that the call budget always expires first. */
    private static final Duration NEVER_FINISHES = Duration.ofSeconds(10);

    /** How long a verifier waits before declaring the pipeline stuck. */
    private static final Duration VERIFY_TIMEOUT = Duration.ofSeconds(5);

    /** The guard under test. */
    private final ReactiveResilienceGuard guard = new ReactiveResilienceGuard();

    @Test
    void shouldEmitTheValueWhenThePolicyAdmitsTheCall() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);

        StepVerifier.create(guard.guard(policy, Mono.just(RESULT))).expectNext(RESULT).verifyComplete();
    }

    @Test
    void shouldEmitEveryValueOfTheMultiValuedPipeline() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);

        StepVerifier.create(guard.guard(policy, Flux.just("a", "b"))).expectNext("a", "b").verifyComplete();
    }

    @Test
    void shouldPassThroughUnboundedPipelineWithoutAcquiringPermit() {

        StepVerifier.create(guard.guard(ResiliencePolicy.inert(), Mono.just(RESULT)))
            .expectNext(RESULT)
            .verifyComplete();
    }

    @Test
    void shouldAbandonTheCallWhenItOutrunsItsBudget() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ofMillis(20));

        StepVerifier.create(guard.guard(policy, Mono.delay(NEVER_FINISHES).map(tick -> RESULT)))
            .expectError(OperationTimedOutException.class)
            .verify(VERIFY_TIMEOUT);
    }

    @Test
    void shouldShedTheCallWhenNoPermitIsFree() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);
        final Mono<String> held = guard.guard(policy, Mono.never());
        final Disposable holder = held.subscribe();

        try {

            StepVerifier.create(guard.guard(policy, Mono.just(RESULT)))
                .expectError(OperationOverloadedException.class)
                .verify(VERIFY_TIMEOUT);
        } finally {

            holder.dispose();
        }
    }

    @Test
    void shouldReturnThePermitWhenTheGuardedPipelineIsCancelled() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);
        final Disposable holder = guard.guard(policy, Mono.never()).subscribe();
        holder.dispose();

        StepVerifier.create(guard.guard(policy, Mono.just(RESULT))).expectNext(RESULT).verifyComplete();
    }

    @Test
    void shouldReturnThePermitWhenTheGuardedPipelineFails() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);

        StepVerifier.create(guard.guard(policy, Mono.error(new IllegalStateException("boom"))))
            .expectError(IllegalStateException.class)
            .verify(VERIFY_TIMEOUT);

        StepVerifier.create(guard.guard(policy, Mono.just(RESULT))).expectNext(RESULT).verifyComplete();
    }

    @Test
    void shouldReturnThePermitWhenTheCallTimesOut() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ofMillis(20));

        StepVerifier.create(guard.guard(policy, Mono.delay(NEVER_FINISHES).map(tick -> RESULT)))
            .expectError(OperationTimedOutException.class)
            .verify(VERIFY_TIMEOUT);

        final ResiliencePolicy untimed = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);
        assertThat(guard.guard(untimed, Mono.just(RESULT)).block(VERIFY_TIMEOUT)).isEqualTo(RESULT);
    }
}
