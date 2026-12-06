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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link ReactiveSubjectErasureOrchestrator}.
 *
 * <p>
 * They hold the two promises the reactive erasure makes beyond clearing rows: it runs in one transaction that joins
 * the subscriber's, and the application's guards and hooks run inside it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveSubjectErasureOrchestratorTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The subject the requests are about. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, "cust-1");

    /** A fixed clock so the recorded instants are deterministic. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-08-01T12:00:00Z"), ZoneOffset.UTC);

    /** The note the first listener leaves before the erasure. */
    private static final String A_BEFORE = "a:before";

    /** The note the first listener leaves after the erasure. */
    private static final String A_AFTER = "a:after";

    /** The failure a refusing guard raises. */
    private static final String LAST_ADMIN = "last administrator";

    /** The failure a failing hook raises. */
    private static final String STORE_DOWN = "token store unavailable";

    /** The event noted when the transaction opens. */
    private static final String BEGIN = "begin";

    /** The event noted when the transaction completes. */
    private static final String COMMIT = "commit";

    /** The event noted when the transaction fails. */
    private static final String ROLLBACK = "rollback";

    /** The event noted when the rows are erased. */
    private static final String ERASE = "erase";

    @Test
    void shouldRunTheWholeErasureInsideOneTransactionWhenAnOperatorIsAvailable() {

        final List<String> events = new ArrayList<>();
        final ReactiveSubjectErasureOrchestrator orchestrator
            = orchestrator(events, List.of(), recordingOperator(events));

        StepVerifier.create(ReactorFlow.toFlux(orchestrator.erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectNextCount(1)
            .verifyComplete();

        assertThat(events).containsExactly(BEGIN, ERASE, COMMIT);
    }

    @Test
    void shouldRunTheGuardsAndHooksInsideTheTransactionAroundTheRows() {

        final List<String> events = new ArrayList<>();
        final ReactiveSubjectErasureListener listener = new Recording("a", events);
        final ReactiveSubjectErasureOrchestrator orchestrator
            = orchestrator(events, List.of(listener), recordingOperator(events));

        StepVerifier.create(ReactorFlow.toFlux(orchestrator.erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectNextCount(1)
            .verifyComplete();

        assertThat(events).containsExactly(BEGIN, A_BEFORE, ERASE, A_AFTER, COMMIT);
    }

    @Test
    void shouldRefuseBeforeAnyRowIsErasedWhenGuardFails() {

        final List<String> events = new ArrayList<>();
        final ReactiveSubjectErasureListener lastAdminGuard = new ReactiveSubjectErasureListener() {

            @Override
            public Flow.Publisher<Void> beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

                return ReactorFlow.toFlow(Mono.error(new IllegalStateException(LAST_ADMIN)));
            }
        };
        final ReactiveSubjectErasureOrchestrator orchestrator
            = orchestrator(events, List.of(lastAdminGuard), recordingOperator(events));

        StepVerifier.create(ReactorFlow.toFlux(orchestrator.erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectErrorMessage(LAST_ADMIN)
            .verify();

        assertThat(events).containsExactly(BEGIN, ROLLBACK);
    }

    @Test
    void shouldRollBackTheErasureWhenHookFails() {

        final List<String> events = new ArrayList<>();
        final ReactiveSubjectErasureListener failingHook = new ReactiveSubjectErasureListener() {

            @Override
            public Flow.Publisher<Void> afterErase(
                final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

                return ReactorFlow.toFlow(Mono.error(new IllegalStateException(STORE_DOWN)));
            }
        };
        final ReactiveSubjectErasureOrchestrator orchestrator
            = orchestrator(events, List.of(failingHook), recordingOperator(events));

        StepVerifier.create(ReactorFlow.toFlux(orchestrator.erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectErrorMessage(STORE_DOWN)
            .verify();

        assertThat(events).containsExactly(BEGIN, ERASE, ROLLBACK);
    }

    @Test
    void shouldConsultTheListenersOneAfterAnotherInBeanOrder() {

        final List<String> events = new ArrayList<>();
        final ReactiveSubjectErasureOrchestrator orchestrator
            = orchestrator(events, List.of(new Recording("a", events), new Recording("b", events)), null);

        StepVerifier.create(ReactorFlow.toFlux(orchestrator.erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectNextCount(1)
            .verifyComplete();

        assertThat(events).containsExactly(A_BEFORE, "b:before", ERASE, A_AFTER, "b:after");
    }

    @Test
    void shouldStillEraseWhenNoTransactionOperatorIsAvailable() {

        final List<String> events = new ArrayList<>();

        StepVerifier
            .create(ReactorFlow.toFlux(orchestrator(events, List.of(), null).erase(SUBJECT, ErasureStrategy.ANONYMIZE)))
            .expectNextCount(1)
            .verifyComplete();

        assertThat(events).containsExactly(ERASE);
    }

    private static ReactiveSubjectErasureOrchestrator orchestrator(
        final List<String> events, final List<ReactiveSubjectErasureListener> listeners,
        final TransactionalOperator operator) {

        return new ReactiveSubjectErasureOrchestrator(List.of(new RecordingContribution(events)), null, null, null,
            listeners, operator, CLOCK);
    }

    // A stand-in that notes when the transaction would begin, commit and roll back around the work it is handed.
    private static TransactionalOperator recordingOperator(final List<String> events) {

        final TransactionalOperator operator = mock(TransactionalOperator.class);
        given(operator.transactional(ArgumentMatchers.<Mono<Object>>any())).willAnswer(invocation -> {

            final Mono<?> work = invocation.getArgument(0);
            return Mono.defer(() -> {

                events.add(BEGIN);
                return work.doOnSuccess(value -> events.add(COMMIT)).doOnError(error -> events.add(ROLLBACK));
            });
        });
        return operator;
    }

    /**
     * A contribution noting that its rows were erased.
     *
     * @param  events where the erasure is noted.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    private record RecordingContribution(List<String> events) implements ReactiveSubjectDataContribution {

        @Override
        public String entityType() {

            return CUSTOMER;
        }

        @Override
        public int erasureOrder() {

            return 0;
        }

        @Override
        public Flux<SubjectRecord> read(final SubjectRef subject) {

            return Flux.empty();
        }

        @Override
        public Mono<Long> erase(final SubjectRef subject, final ErasureStrategy strategy) {

            return Mono.fromSupplier(() -> {

                events.add(ERASE);
                return 1L;
            });
        }
    }

    /**
     * A listener noting each callback with its name.
     *
     * @param  name   the name noted.
     * @param  events where the callbacks are noted.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    private record Recording(String name, List<String> events) implements ReactiveSubjectErasureListener {

        @Override
        public Flow.Publisher<Void> beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

            return ReactorFlow.toFlow(Mono.fromRunnable(() -> events.add(name + ":before")));
        }

        @Override
        public Flow.Publisher<Void> afterErase(
            final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

            return ReactorFlow.toFlow(Mono.fromRunnable(() -> events.add(name + ":after")));
        }
    }
}
