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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Opens a GraphQL subscription over the entity's committed change feed.
 *
 * <p>
 * A GraphQL subscription and the streaming transport are the same thing
 * seen through two protocols, so both ride the one neutral
 * {@code ChangeFeedPort} rather than each maintaining its own event
 * path. A change therefore reaches every subscriber of either transport,
 * and the tenant scoping applied to one applies identically to the
 * other.
 * </p>
 *
 * <p>
 * The port speaks {@code Flow.Publisher} — the JDK type — and Reactor
 * stays on this side of the boundary, which is what keeps the neutral
 * contract free of a reactive vendor.
 * </p>
 *
 * {@snippet :
 *
 * Flux<ChangeEvent> changes = bridge.subscribe("Order", tenantId);
 * }
 *
 * @author Malcolm Rozé
 * @see    ChangeFeedPort
 * @since  0.9.0
 */
public class GraphQlSubscriptionBridge {

    /** The neutral change feed subscriptions are served from. */
    private final ChangeFeedPort changeFeedPort;

    /**
     * Creates a bridge over the given change feed.
     *
     * @param changeFeedPort the neutral change-feed port.
     */
    public GraphQlSubscriptionBridge(final ChangeFeedPort changeFeedPort) {

        this.changeFeedPort = Objects.requireNonNull(changeFeedPort, "changeFeedPort");
    }

    /**
     * Subscribes to the committed changes of one entity type.
     *
     * @param  entityType the simple name of the entity to follow.
     * @param  tenant     the tenant to scope the feed to, or
     *                    {@code null} in a single-tenant application.
     * @return            the change events as they commit.
     */
    public Flux<ChangeEvent> subscribe(final String entityType, final @Nullable String tenant) {

        Objects.requireNonNull(entityType, "entityType");
        final ChangeFeedRequest request = ChangeFeedRequest.ofType(entityType, tenant);
        return ReactorFlow.toFlux(changeFeedPort.subscribe(request));
    }
}
