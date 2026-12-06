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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.ReactiveTransaction;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a write routed through {@link ReactiveServiceTransactional} runs inside the transaction it
 * opens — measured where it matters, below a {@code Flow.Publisher} port, which is where the transaction
 * used to vanish.
 */
class ReactiveServiceTransactionalTest {

    @Test
    @DisplayName("Should let a write below a Flow port see the transaction the service opened")
    void shouldLetWriteBelowFlowPortSeeTheTransaction() {

        final CountingManager manager = new CountingManager();
        final ReactiveServiceTransactional service = () -> new ReactiveWriteTransaction(manager);

        StepVerifier.create(ReactorFlow.toMono(service.transactional(portWrite())))
            .expectNext(Boolean.TRUE)
            .verifyComplete();
        assertThat(manager.commits).as("the write committed once").hasValue(1);
    }

    @Test
    @DisplayName("Should find no transaction below the port when the write is not routed through the service")
    void shouldFindNoTransactionWhenWriteIsNotRouted() {

        StepVerifier.create(ReactorFlow.toMono(portWrite())).expectError(NoTransactionException.class).verify();
    }

    @Test
    @DisplayName("Should run the write unchanged when the application has no transaction manager")
    void shouldRunTheWriteUnchangedWithoutTransactionManager() {

        final ReactiveServiceTransactional service = () -> new ReactiveWriteTransaction(null);

        StepVerifier.create(ReactorFlow.toMono(service.transactional(ReactorFlow.toFlow(Mono.just(Boolean.TRUE)))))
            .expectNext(Boolean.TRUE)
            .verifyComplete();
    }

    /**
     * What a persistence adapter hands the service: a port publisher that reads the transaction.
     *
     * @return a publisher emitting {@code true} when it runs inside a transaction, and failing otherwise.
     */
    private static Flow.Publisher<Boolean> portWrite() {

        return ReactorFlow
            .toFlow(TransactionSynchronizationManager.forCurrentTransaction().map(manager -> Boolean.TRUE));
    }

    /** A transaction manager that only counts, so no database is needed. */
    private static final class CountingManager implements ReactiveTransactionManager {

        /** How many transactions committed. */
        private final AtomicInteger commits = new AtomicInteger();

        @Override
        public Mono<ReactiveTransaction> getReactiveTransaction(final @Nullable TransactionDefinition definition) {

            return Mono.just(new OpenTransaction());
        }

        @Override
        public Mono<Void> commit(final ReactiveTransaction transaction) {

            return Mono.fromRunnable(commits::incrementAndGet);
        }

        @Override
        public Mono<Void> rollback(final ReactiveTransaction transaction) {

            return Mono.empty();
        }
    }

    /** A new, active transaction with nothing behind it. */
    private static final class OpenTransaction implements ReactiveTransaction {

        @Override
        public boolean isNewTransaction() {

            return true;
        }

        @Override
        public void setRollbackOnly() {

            // Nothing to mark: the counting manager never rolls back.
        }

        @Override
        public boolean isRollbackOnly() {

            return false;
        }

        @Override
        public boolean isCompleted() {

            return false;
        }
    }
}
