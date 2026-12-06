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

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A reactive service whose writes run in one transaction with the statements
 * beneath them.
 *
 * <p>
 * Every reactive write service mixes this in and routes its default write
 * methods through {@link #transactional(Flow.Publisher)} instead of carrying
 * {@code @Transactional}, which cannot reach inside a method returning a
 * {@code Flow.Publisher} — see {@link ReactiveWriteTransaction} for why. A
 * check-then-write, such as the existence gate in front of a delete or the
 * load in front of a patch, therefore runs on the same connection and commits
 * or rolls back as one.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class OrderService implements ReactiveServiceSave<UUID, Order> {
 *
 *     private final ReactiveWriteTransaction writeTransaction;
 *
 *     @Override
 *     public ReactiveWriteTransaction getWriteTransaction() {
 *
 *         return writeTransaction;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface ReactiveServiceTransactional {

    /**
     * The seam the service opens its write transactions through.
     *
     * @return the application's reactive write-transaction seam.
     */
    ReactiveWriteTransaction getWriteTransaction();

    /**
     * Runs a write, which emits at most one element, inside a transaction.
     *
     * @param  <T>   the element type.
     * @param  write the write to run.
     * @return       the same write, joined to a transaction when one is
     *               available.
     */
    default <T> Flow.Publisher<T> transactional(final Flow.Publisher<T> write) {

        return ReactorFlow.toFlow(getWriteTransaction().run(ReactorFlow.toMono(write)));
    }
}
