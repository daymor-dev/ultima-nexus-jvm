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

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceCallable;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;

/**
 * The read-replica routing {@link PersistenceBehavior} backend — marks a
 * side-effect-free {@link PersistenceOperationKind#READ read} as replica-preferred
 * so {@link RoutingDataSource} sends it to the read replica, while a
 * {@link PersistenceOperationKind#WRITE write} passes through untouched and lands
 * on the primary.
 *
 * <p>
 * Wrapping a generated output port with this behavior is what opts that entity's
 * reads onto the replica. For a {@code READ} it opens a
 * {@link ReplicaRoutingContext.Scope routing scope} with
 * {@link ReplicaRoutingContext#markReplica()} in a try-with-resources, so the
 * preference is bound to exactly this invocation and cleared on exit — normal or
 * exceptional — and never leaks to a later call on a pooled thread. A
 * {@code WRITE} is invoked directly, leaving the thread unmarked so the routing
 * datasource resolves the primary.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceBehavior routing = new ReplicaRoutingPersistenceBehavior();
 *
 * Company found = routing.around(PersistenceOperationKind.READ, "companyOutputPort", () -> repository.findById(id));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReplicaRoutingContext
 * @see    RoutingDataSource
 * @see    PersistenceBehavior
 * @since  0.9.0
 */
public final class ReplicaRoutingPersistenceBehavior implements PersistenceBehavior {

    @Override
    @SuppressWarnings("try")
    public <T extends @Nullable Object> T around(
        final PersistenceOperationKind kind, final String portName, final PersistenceCallable<T> call)
        throws Exception {

        if (kind == PersistenceOperationKind.READ) {

            try (ReplicaRoutingContext.Scope ignored = ReplicaRoutingContext.markReplica()) {

                return call.call();
            }
        }
        return call.call();
    }
}
