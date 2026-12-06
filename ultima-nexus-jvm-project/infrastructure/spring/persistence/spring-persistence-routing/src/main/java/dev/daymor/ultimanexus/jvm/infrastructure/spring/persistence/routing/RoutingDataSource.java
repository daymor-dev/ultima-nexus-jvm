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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * A {@link AbstractRoutingDataSource} that dispatches each connection request to
 * the primary or the read replica based on the current thread's routing hint —
 * the datasource that makes {@link ReplicaRoutingPersistenceBehavior}'s replica
 * preference physical.
 *
 * <p>
 * On every connection resolution it returns {@link RoutingKey#REPLICA} when
 * either the thread was marked replica-preferred by {@link ReplicaRoutingContext}
 * (the read-routing behavior) or the current transaction is read-only
 * ({@code @Transactional(readOnly = true)}), and {@link RoutingKey#PRIMARY}
 * otherwise. The config module builds the {@code targetDataSources} map keyed by
 * {@link RoutingKey} and sets {@code PRIMARY} as the default target, so a thread
 * that never expressed a preference lands on the primary.
 * </p>
 *
 * {@snippet :
 * RoutingDataSource routing = new RoutingDataSource();
 * routing.setTargetDataSources(Map.of(RoutingDataSource.RoutingKey.PRIMARY, primaryDataSource,
 *     RoutingDataSource.RoutingKey.REPLICA, replicaDataSource));
 * routing.setDefaultTargetDataSource(primaryDataSource);
 * routing.afterPropertiesSet();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReplicaRoutingContext
 * @see    ReplicaRoutingPersistenceBehavior
 * @since  0.9.0
 */
public final class RoutingDataSource extends AbstractRoutingDataSource {

    /**
     * The datasource lookup keys the routing map is keyed by — one for the
     * write primary, one for the read replica.
     *
     * {@snippet :
     *
     * Object key = RoutingDataSource.RoutingKey.REPLICA;
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum RoutingKey {

        /**
         * The write primary — the default target for any unmarked call.
         */
        PRIMARY,

        /**
         * The read replica — the target for a side-effect-free read.
         */
        REPLICA
    }

    /**
     * Resolves the lookup key for the current connection, never {@code null}.
     *
     * @return {@link RoutingKey#REPLICA} when the thread prefers the replica or
     *         runs a read-only transaction, {@link RoutingKey#PRIMARY} otherwise
     */
    @Override
    protected @Nullable Object determineCurrentLookupKey() {

        if (ReplicaRoutingContext.isReplicaPreferred()
            || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {

            return RoutingKey.REPLICA;
        }
        return RoutingKey.PRIMARY;
    }
}
