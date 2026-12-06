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

package dev.daymor.ultimanexus.jvm.application.contract.persistence;

/**
 * Whether a persistence-port call reads or writes — the single axis a
 * {@link PersistenceBehavior} needs to decide retry safety and datasource
 * routing.
 *
 * <p>
 * A {@code READ} call ({@code findById}, {@code findAll}, {@code existsById},
 * {@code count}) is side-effect-free, so it is always safe to retry and may be
 * routed to a read replica. A {@code WRITE} call ({@code save},
 * {@code updateById}, {@code deleteById}, {@code restore}) mutates the store, so
 * it must run against the primary and is retried only when the framework can
 * prove the failure left no partial effect (a transient connection or deadlock
 * failure that rolled the transaction back). The behavior chain, not this enum,
 * enforces those rules — the kind is the neutral fact the chain reasons over.
 * </p>
 *
 * {@snippet :
 * PersistenceOperationKind kind = PersistenceOperationKind.READ;
 *
 * if (kind == PersistenceOperationKind.READ) {
 *
 *     // safe to route to a replica and to retry freely
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistenceBehavior
 * @since  0.9.0
 */
public enum PersistenceOperationKind {

    /**
     * A side-effect-free read — retryable and replica-routable.
     */
    READ,

    /**
     * A store-mutating write — primary-only, retried only when the failure
     * is provably effect-free.
     */
    WRITE
}
