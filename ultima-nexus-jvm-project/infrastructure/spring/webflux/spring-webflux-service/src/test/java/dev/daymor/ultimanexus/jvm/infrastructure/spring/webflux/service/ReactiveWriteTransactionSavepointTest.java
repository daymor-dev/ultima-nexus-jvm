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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.NestedTransactionNotSupportedException;
import org.springframework.transaction.ReactiveTransaction;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link ReactiveWriteTransaction#runInSavepoint}: a transaction manager that cannot open a savepoint
 * makes the {@code BEST_EFFORT} strategy fail with a message naming the requirement, instead of running the
 * items without their isolation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveWriteTransactionSavepointTest {

    /** The value the write emits. */
    private static final String ITEM = "item";

    @Test
    @DisplayName("Should fail naming the requirement when the manager refuses the nested transaction")
    void shouldFailNamingTheRequirementWhenManagerRefusesNestedTransaction() {

        final ReactiveWriteTransaction transaction = new ReactiveWriteTransaction(new RefusingManager());

        StepVerifier.create(transaction.runInSavepoint(Mono.just(ITEM)))
            .expectErrorSatisfies(error -> assertThat(error).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BEST_EFFORT")
                .hasMessageContaining("savepoint")
                .hasMessageContaining("R2dbcTransactionManager")
                .hasCauseInstanceOf(NestedTransactionNotSupportedException.class))
            .verify();
    }

    @Test
    @DisplayName("Should run the item unchanged when there is no transaction manager at all")
    void shouldRunTheItemUnchangedWithoutTransactionManager() {

        final ReactiveWriteTransaction transaction = new ReactiveWriteTransaction(null);

        StepVerifier.create(transaction.runInSavepoint(Mono.just(ITEM))).expectNext(ITEM).verifyComplete();
    }

    /** A manager that refuses a nested transaction the way Spring's default does when nesting is not allowed. */
    private static final class RefusingManager implements ReactiveTransactionManager {

        @Override
        public Mono<ReactiveTransaction> getReactiveTransaction(final @Nullable TransactionDefinition definition) {

            return Mono.error(new NestedTransactionNotSupportedException("nested transactions are not allowed"));
        }

        @Override
        public Mono<Void> commit(final ReactiveTransaction transaction) {

            return Mono.empty();
        }

        @Override
        public Mono<Void> rollback(final ReactiveTransaction transaction) {

            return Mono.empty();
        }
    }
}
