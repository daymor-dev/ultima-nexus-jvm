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

import java.time.Duration;

/**
 * A blocking bridge gave up waiting: the reactive call it was waiting on did not
 * complete within the call timeout.
 *
 * <p>
 * The message names what was awaited, the limit and the property that raises it.
 * A call that fails on its own is not wrapped: only the wait that ran out becomes
 * this exception.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     CallBlocking.await("the embedding", work);
 * } catch (CallBlockingException failure) {
 *
 *     log.warn(failure.getMessage());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CallBlocking
 * @since  0.9.0
 */
public class CallBlockingException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /** What was awaited. */
    private final String awaited;

    /** The limit that passed. */
    private final Duration bound;

    /**
     * Creates the failure.
     *
     * @param message the actionable description.
     * @param what    what was awaited.
     * @param limit   the limit that passed.
     */
    public CallBlockingException(final String message, final String what, final Duration limit) {

        super(message);
        this.awaited = what;
        this.bound = limit;
    }

    /**
     * Creates the failure with the error that caused it.
     *
     * @param message the actionable description.
     * @param what    what was awaited.
     * @param limit   the limit that passed.
     * @param cause   the underlying error.
     */
    public CallBlockingException(final String message, final String what, final Duration limit, final Throwable cause) {

        super(message, cause);
        this.awaited = what;
        this.bound = limit;
    }

    /**
     * What was awaited, as the caller named it.
     *
     * @return the label.
     */
    public String what() {

        return awaited;
    }

    /**
     * The limit that passed without an answer.
     *
     * @return the limit.
     */
    public Duration limit() {

        return bound;
    }
}
