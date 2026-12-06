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

import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.ReactiveTransaction;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortRestoreById;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link ReactiveServiceRestoreById} restores inside the write transaction it opens, and lets the output
 * port's not-found signal through untouched.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceRestoreByIdTest {

    /** A sample identity. */
    private static final Integer ID = 7;

    @Test
    void shouldRestoreInsideTheWriteTransactionWhenRestoring() {

        final CountingManager manager = new CountingManager();
        final ReactiveServiceRestoreById<Integer> service = service(
            id -> ReactorFlow.toFlow(TransactionSynchronizationManager.forCurrentTransaction().then()), manager);

        StepVerifier.create(ReactorFlow.toMono(service.restoreById(ID))).verifyComplete();

        assertThat(manager.commits).as("the restore ran in a transaction that committed once").hasValue(1);
    }

    @Test
    void shouldSignalNotFoundAndNotCommitWhenNoDeletedRowCarriesTheId() {

        final CountingManager manager = new CountingManager();
        final ReactiveServiceRestoreById<Integer> service
            = service(id -> ReactorFlow.toFlow(Mono.<Void>error(new NotFoundException(Object.class, id))), manager);

        StepVerifier.create(ReactorFlow.toMono(service.restoreById(ID))).expectError(NotFoundException.class).verify();

        assertThat(manager.commits).as("a restore that matched nothing commits nothing").hasValue(0);
    }

    private static ReactiveServiceRestoreById<Integer> service(
        final ReactiveOutputPortRestoreById<Integer> output, final CountingManager manager) {

        return new ReactiveServiceRestoreById<>() {

            @Override
            public ReactiveOutputPortRestoreById<Integer> getReactiveOutputPortRestoreById() {

                return output;
            }

            @Override
            public ReactiveWriteTransaction getWriteTransaction() {

                return new ReactiveWriteTransaction(manager);
            }
        };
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
