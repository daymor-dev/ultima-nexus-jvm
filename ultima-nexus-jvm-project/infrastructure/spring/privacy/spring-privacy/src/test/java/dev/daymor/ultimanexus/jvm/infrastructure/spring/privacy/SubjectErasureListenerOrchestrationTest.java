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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for the part the application takes in {@link SubjectErasureOrchestrator}: its guards and hooks, and the
 * transaction they share with the erasure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubjectErasureListenerOrchestrationTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The subject the requests are about. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, "cust-1");

    /** A fixed clock so the recorded instants are deterministic. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-08-01T12:00:00Z"), ZoneOffset.UTC);

    /** Rows the customer contribution reports. */
    private static final long CUSTOMER_ROWS = 1L;

    @Test
    void shouldLetGuardRefuseBeforeAnythingIsErased() {

        final RecordingContribution customer = new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS);
        final SubjectErasureListener lastAdminGuard = new SubjectErasureListener() {

            @Override
            public void beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

                throw new IllegalStateException("the last administrator cannot be erased");
            }
        };

        assertThatThrownBy(() -> orchestratorWith(List.of(customer), List.of(lastAdminGuard)).erase(SUBJECT,
            ErasureStrategy.ANONYMIZE)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("last administrator");
        assertThat(customer.erasedCalls()).isZero();
    }

    @Test
    void shouldRunThePostEraseHookAfterTheRowsAreErasedWithTheReport() {

        final RecordingContribution customer = new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS);
        final List<String> sequence = new ArrayList<>();
        customer.onErase(sequence::add);
        final List<ErasureReport> reported = new ArrayList<>();
        final SubjectErasureListener forgetSessions = new SubjectErasureListener() {

            @Override
            public
                void afterErase(final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

                sequence.add("hook:" + strategy);
                reported.add(report);
            }
        };

        final ErasureReport returned
            = orchestratorWith(List.of(customer), List.of(forgetSessions)).erase(SUBJECT, ErasureStrategy.HARD_DELETE);

        assertThat(sequence).containsExactly(CUSTOMER, "hook:HARD_DELETE");
        assertThat(reported).singleElement().isSameAs(returned);
    }

    @Test
    void shouldLetFailingPostEraseHookReachCallerSoTransactionRollsBack() {

        final SubjectErasureListener failing = new SubjectErasureListener() {

            @Override
            public
                void afterErase(final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

                throw new IllegalStateException("token store unavailable");
            }
        };

        assertThatThrownBy(
            () -> orchestratorWith(List.of(new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS)), List.of(failing))
                .erase(SUBJECT, ErasureStrategy.ANONYMIZE))
            .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldConsultEveryListenerInBeanOrder() {

        final List<String> calls = new ArrayList<>();
        final SubjectErasureListener first = new RecordingListener("first", calls);
        final SubjectErasureListener second = new RecordingListener("second", calls);

        orchestratorWith(List.of(new RecordingContribution(CUSTOMER, 0, CUSTOMER_ROWS)), List.of(first, second))
            .erase(SUBJECT, ErasureStrategy.ANONYMIZE);

        assertThat(calls).containsExactly("first:before", "second:before", "first:after", "second:after");
    }

    // The erasure joins a transaction the caller already opened — owned data and session tokens erased alongside it
    // commit or roll back as one — which is REQUIRED propagation; a REQUIRES_NEW here would commit it on its own.
    @Test
    void shouldJoinTheCallersTransactionWhenErasing() throws NoSuchMethodException {

        final Transactional transactional
            = SubjectErasureOrchestrator.class.getMethod("erase", SubjectRef.class, ErasureStrategy.class)
                .getAnnotation(Transactional.class);

        assertThat(transactional).isNotNull();
        assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
        assertThat(transactional.readOnly()).isFalse();
    }

    private static SubjectErasureOrchestrator orchestratorWith(
        final List<SubjectDataContribution> contributions, final List<SubjectErasureListener> listeners) {

        return new SubjectErasureOrchestrator(contributions, new PrivacySupportPorts(provider(null), provider(null),
            provider(null), provider(null), listeners(listeners)), CLOCK);
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<SubjectErasureListener> listeners(final List<SubjectErasureListener> listeners) {

        final ObjectProvider<SubjectErasureListener> objectProvider = mock(ObjectProvider.class);
        given(objectProvider.orderedStream()).willAnswer(invocation -> listeners.stream());
        return objectProvider;
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> provider(final @Nullable T value) {

        final ObjectProvider<T> objectProvider = mock(ObjectProvider.class);
        given(objectProvider.getIfAvailable()).willReturn(value);
        return objectProvider;
    }

    /**
     * A listener noting each callback with its name.
     *
     * @param  name  the name noted.
     * @param  calls where the callbacks are noted.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    private record RecordingListener(String name, List<String> calls) implements SubjectErasureListener {

        @Override
        public void beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

            calls.add(name + ":before");
        }

        @Override
        public void afterErase(final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

            calls.add(name + ":after");
        }
    }
}
