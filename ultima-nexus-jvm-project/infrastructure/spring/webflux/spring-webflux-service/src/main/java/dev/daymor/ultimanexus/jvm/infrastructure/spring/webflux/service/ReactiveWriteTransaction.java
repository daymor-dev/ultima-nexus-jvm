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

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.transaction.NestedTransactionNotSupportedException;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import reactor.core.publisher.Mono;

/**
 * Runs a reactive write inside a transaction the write's own Reactor chain can
 * see.
 *
 * <p>
 * {@code @Transactional} cannot do this for a method whose return type is a
 * {@link java.util.concurrent.Flow.Publisher}. Spring adapts that return value
 * with Reactor's {@code JdkFlowAdapter}, which does not pass the subscriber
 * context on, so the transaction is opened <em>around</em> the body rather
 * than in it: it holds a pooled connection while the body's statements borrow
 * others and auto-commit on them. Nothing is atomic, and once enough requests
 * run at once every connection sits idle inside a transaction waiting for a
 * second one, and the application stops answering.
 * </p>
 *
 * <p>
 * Opening the transaction with a {@link TransactionalOperator} inside the
 * chain, where the body is subscribed, puts it in the context the database
 * client reads — provided the body's publishers cross the {@code Flow}
 * boundary through {@code ReactorFlow}, which keeps that context.
 * </p>
 *
 * <p>
 * When no {@link ReactiveTransactionManager} is available — a reactive
 * application with no transactional store — the write runs unchanged, so a
 * store-free stack keeps working.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Order> saved = writeTransaction.run(orderChain);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceTransactional
 * @since  0.9.0
 */
public final class ReactiveWriteTransaction {

    /** The name of the write argument in a null-check message. */
    private static final String WRITE = "write";

    /** Wraps a chain in a reactive transaction; absent when no manager exists. */
    private final @Nullable TransactionalOperator operator;

    /** Wraps a chain in a savepoint of the surrounding transaction; absent when no manager exists. */
    private final @Nullable TransactionalOperator savepointOperator;

    /**
     * Creates the write-transaction seam.
     *
     * @param transactionManager the reactive transaction manager, or
     *                           {@code null} when the application has none.
     */
    public ReactiveWriteTransaction(final @Nullable ReactiveTransactionManager transactionManager) {

        if (transactionManager == null) {

            this.operator = null;
            this.savepointOperator = null;
        } else {

            this.operator = TransactionalOperator.create(transactionManager);
            this.savepointOperator = TransactionalOperator.create(transactionManager,
                new DefaultTransactionDefinition(TransactionDefinition.PROPAGATION_NESTED));
        }
    }

    /**
     * Runs the write inside a reactive transaction the chain can observe.
     *
     * @param  <T>   the type the write emits.
     * @param  write the write chain to run transactionally.
     * @return       the write, wrapped in a transaction when one is available.
     */
    public <T> Mono<T> run(final Mono<T> write) {

        Objects.requireNonNull(write, WRITE);

        if (operator == null) {

            return write;
        }
        return operator.transactional(write);
    }

    /**
     * Whether a transaction can be opened, which is what a write that must be undone afterwards needs.
     *
     * @return {@code true} when a transaction manager is available.
     */
    public boolean isTransactional() {

        return operator != null;
    }

    /**
     * Runs the write inside a reactive transaction that is rolled back when the write completes, so the
     * caller sees what the write would do without any of it being kept.
     *
     * @param  <T>                   the type the write emits.
     * @param  write                 the write chain to run and then undo.
     * @return                       the write's result, after its transaction was rolled back.
     * @throws IllegalStateException when no transaction manager is available, because nothing could be undone.
     */
    public <T> Mono<T> runRollingBack(final Mono<T> write) {

        Objects.requireNonNull(write, WRITE);

        if (operator == null) {

            return Mono.error(new IllegalStateException("A write can only be previewed inside a transaction"));
        }
        return operator.execute(transaction -> {

            transaction.setRollbackOnly();
            return write;
        }).next();
    }

    /**
     * Runs the write inside a savepoint of the transaction the chain already runs in.
     *
     * <p>
     * An error from the write rolls the work back to the savepoint only and is re-emitted, so the caller
     * decides whether the surrounding transaction survives it. This is what gives the {@code BEST_EFFORT}
     * strategy its meaning: a refused item leaves no trace while the items around it commit with the outer
     * transaction. A reactive transaction manager that cannot open a savepoint refuses the call with an
     * {@link IllegalStateException}
     * naming the requirement, so the strategy never runs silently without its isolation; Spring's
     * {@code R2dbcTransactionManager} opens one through the R2DBC {@code createSavepoint} operation.
     * </p>
     *
     * @param  <T>   the type the write emits.
     * @param  write the write chain to isolate.
     * @return       the write, wrapped in a savepoint when a transaction manager is available.
     */
    public <T> Mono<T> runInSavepoint(final Mono<T> write) {

        Objects.requireNonNull(write, WRITE);

        if (savepointOperator == null) {

            return write;
        }
        return savepointOperator.transactional(write)
            .onErrorMap(NestedTransactionNotSupportedException.class, cause -> new IllegalStateException(
                "BulkStrategy.BEST_EFFORT needs a reactive transaction manager that can open a savepoint, such as "
                    + "Spring's R2dbcTransactionManager (Spring Framework 6.0.10 or later) with nested transactions "
                    + "allowed; the configured manager refused the nested transaction. Use PARTIAL or "
                    + "ALL_OR_NOTHING, or configure a savepoint-capable manager.",
                cause));
    }
}
