/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow;

/**
 * A blocking bridge was called on a thread that must never block, such as a Reactor
 * {@code parallel} thread or a Netty event-loop thread.
 *
 * <p>
 * Waiting on such a thread would stall every other request the thread serves, and Reactor
 * itself refuses it. The bridge refuses first, before it subscribes to the call, so the
 * reactive call is not started and nothing it would consume (quota, a database round trip)
 * is spent. The message names what was awaited and the non-blocking alternative.
 * </p>
 *
 * {@snippet :
 *
 * // On a reactive route, stay reactive and keep the same bound:
 * return CallBlocking.bounded("the embedding", reactiveCall);
 * }
 *
 * @author Malcolm Rozé
 * @see    CallBlocking
 * @since  0.9.0
 */
public class BlockingOnNonBlockingThreadException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /** What would have been awaited. */
    private final String awaited;

    /**
     * Creates the failure.
     *
     * @param message the actionable description.
     * @param what    what would have been awaited.
     */
    public BlockingOnNonBlockingThreadException(final String message, final String what) {

        super(message);
        this.awaited = what;
    }

    /**
     * What would have been awaited, as the caller named it.
     *
     * @return the label.
     */
    public String what() {

        return awaited;
    }
}
