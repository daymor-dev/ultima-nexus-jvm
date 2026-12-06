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

package dev.daymor.ultimanexus.jvm.application.contract.client;

/**
 * The streaming peer of {@link ClientTransport}: opens a long-lived
 * Server-Sent-Events connection to a remote service's change feed and runs a
 * callback on each event.
 *
 * <p>
 * The generated typed client is request/response over {@link ClientTransport};
 * this contract adds the one streaming shape a multi-repo consumer needs — a
 * live change feed. It resolves the request's logical service to a base URL the
 * same way {@link ClientTransport} does, so a consumer configures one service map
 * for both. Keeping it a separate interface means a transport that has no
 * streaming story is not forced to implement one, and a consumer that never
 * live-updates pulls in nothing extra.
 * </p>
 *
 * {@snippet :
 *
 * ClientStreamTransport.StreamSubscription subscription
 *     = streamTransport.stream("orders", "/stream", () -> reloadTheOrderList());
 *
 * // later, when the view closes:
 * subscription.cancel();
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientTransport
 * @since  0.9.0
 */
@FunctionalInterface
public interface ClientStreamTransport {

    /**
     * Opens a Server-Sent-Events connection to the given service's path and runs
     * {@code onEvent} once per received event until the returned handle is cancelled.
     *
     * <p>
     * The returned handle cancels the connection, so a consumer that opens a stream
     * while a view is shown and cancels it when the view goes away leaks no
     * connection. {@code onEvent} may run on a transport thread; a consumer marshals
     * back onto its own thread before touching shared state.
     * </p>
     *
     * @param  service the logical service whose base URL the transport resolves
     * @param  path    the change-feed path relative to the service base, such as
     *                 {@code /orders/stream}
     * @param  onEvent the action run once per received event
     * @return         the subscription handle; cancelling it stops the events
     */
    StreamSubscription stream(String service, String path, Runnable onEvent);

    /**
     * The handle an open stream hands back, cancelled when the consumer no longer
     * wants the events.
     *
     * <p>
     * Cancelling declares no checked exception: a consumer cancels while tearing a
     * view down, where a failure to release the connection must not break that
     * teardown, so an implementation handles its own transport errors rather than
     * surfacing them here.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    interface StreamSubscription {

        /**
         * Cancels the connection and stops the events.
         */
        void cancel();
    }
}
