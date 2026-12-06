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

/**
 * The thread-local routing hint that marks the current thread as preferring the
 * read replica — the seam {@link ReplicaRoutingPersistenceBehavior} uses to opt a
 * side-effect-free read onto the replica that {@link RoutingDataSource} then
 * honours.
 *
 * <p>
 * A caller opens a {@link Scope} with {@link #markReplica()} around a read and
 * closes it (via try-with-resources) when the read completes, so the preference
 * is bound to exactly that call and never leaks to a later, unrelated call on a
 * pooled thread. {@link RoutingDataSource} reads {@link #isReplicaPreferred()}
 * when it resolves the datasource for the current connection; when no scope is
 * open the flag reads as {@code false}, so a thread that never opened a scope
 * always routes to the primary.
 * </p>
 *
 * {@snippet :
 *
 * try (ReplicaRoutingContext.Scope ignored = ReplicaRoutingContext.markReplica()) {
 *
 *     return repository.findById(id); // routed to the replica
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RoutingDataSource
 * @see    ReplicaRoutingPersistenceBehavior
 * @since  0.9.0
 */
public final class ReplicaRoutingContext {

    /** Marks the current thread as preferring the replica; absent means primary. */
    private static final ThreadLocal<Boolean> REPLICA_PREFERRED = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private ReplicaRoutingContext() {

        // Not instantiable
    }

    /**
     * Marks the current thread as preferring the read replica and returns an
     * {@link AutoCloseable} scope that clears the preference on close.
     *
     * {@snippet :
     *
     * try (ReplicaRoutingContext.Scope ignored = ReplicaRoutingContext.markReplica()) {
     *
     *     boolean replica = ReplicaRoutingContext.isReplicaPreferred(); // true
     * }
     * }
     *
     * @return an open scope; close it (via try-with-resources) to clear the hint
     */
    public static Scope markReplica() {

        REPLICA_PREFERRED.set(Boolean.TRUE);
        return new Scope();
    }

    /**
     * Tells whether the current thread prefers the read replica.
     *
     * {@snippet :
     *
     * if (ReplicaRoutingContext.isReplicaPreferred()) {
     *
     *     // resolve the replica datasource
     * }
     * }
     *
     * @return {@code true} while a scope is open on the thread, {@code false}
     *         otherwise
     */
    public static boolean isReplicaPreferred() {

        return Boolean.TRUE.equals(REPLICA_PREFERRED.get());
    }

    private static void clear() {

        REPLICA_PREFERRED.remove();
    }

    /**
     * The open replica-routing preference on a thread — closing it clears the
     * hint so it never leaks to a later call on a pooled thread.
     *
     * <p>
     * Obtained from {@link ReplicaRoutingContext#markReplica()} and closed via
     * try-with-resources. {@link #close()} declares no checked exception, so the
     * surrounding block never gains a spurious checked type from the resource.
     * </p>
     *
     * {@snippet :
     *
     * try (ReplicaRoutingContext.Scope ignored = ReplicaRoutingContext.markReplica()) {
     *
     *     // replica-preferred here
     * }
     * // preference cleared here
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class Scope implements AutoCloseable {

        private Scope() {

            // Opened only by markReplica()
        }

        @Override
        public void close() {

            clear();
        }
    }
}
