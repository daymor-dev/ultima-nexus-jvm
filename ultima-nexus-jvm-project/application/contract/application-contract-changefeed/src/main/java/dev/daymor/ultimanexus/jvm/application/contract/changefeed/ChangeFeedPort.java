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

package dev.daymor.ultimanexus.jvm.application.contract.changefeed;

import java.util.concurrent.Flow;

/**
 * The outbound seam a transport endpoint connects to for a live feed of
 * {@link ChangeEvent}s.
 *
 * <p>
 * A subscription is a cold, per-connection {@link Flow.Publisher}: calling
 * {@link #subscribe(ChangeFeedRequest)} opens a feed scoped to the
 * request, and every committed change matching that scope is delivered
 * until the subscriber cancels. The contract is the JDK-native
 * {@code Flow.Publisher} so the neutral core never depends on a reactive
 * library — the SSE and WebSocket adapters convert it to their own type
 * (a Reactor {@code Flux}) at the infrastructure boundary.
 * </p>
 *
 * <p>
 * The feed is broadcast, not replayed: a subscriber receives changes that
 * occur after it subscribes, never a backlog. A busy feed applies
 * back-pressure through the {@code Flow} subscription — a slow subscriber
 * that stops requesting is dropped rather than allowed to grow an
 * unbounded buffer.
 * </p>
 *
 * {@snippet :
 * ChangeFeedPort port = ...;
 * Flow.Publisher<ChangeEvent> feed = port.subscribe(ChangeFeedRequest.ofType("Order", tenantId));
 * }
 *
 * @author Malcolm Rozé
 * @see    ChangeFeedRequest
 * @see    ChangeFeedPublisher
 * @since  0.9.0
 */
@FunctionalInterface
public interface ChangeFeedPort {

    /**
     * Opens a live feed of the changes matching the request's scope.
     *
     * @param  request the scope to follow, never {@code null}.
     * @return         a cold {@link Flow.Publisher} of the matching
     *                 changes, never {@code null}.
     */
    Flow.Publisher<ChangeEvent> subscribe(ChangeFeedRequest request);
}
