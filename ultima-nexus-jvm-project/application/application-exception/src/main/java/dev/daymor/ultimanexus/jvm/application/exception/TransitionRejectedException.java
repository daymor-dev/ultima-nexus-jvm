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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.io.Serial;

import org.jspecify.annotations.Nullable;

/**
 * Exception indicating that a lifecycle state transition was refused
 * because it is not legal from the entity's current state.
 *
 * <p>
 * Raised when a client drives a state-machine event that the current
 * state does not permit — either no transition is declared for the
 * {@code (currentState, event)} pair, or a declared transition's guard
 * predicate evaluated to {@code false}. The request itself is
 * well-formed and the entity exists; the server declines because the
 * transition would violate the declared lifecycle graph, so the adapter
 * layer maps this to HTTP 409 Conflict — the resource's current state
 * conflicts with the requested change.
 * </p>
 *
 * <p>
 * Carries the fixed error code {@code "transition_rejected"}. The
 * framework's generated state-machine use case raises it when the
 * neutral transition engine returns a rejection, so adopters do not
 * throw it by hand; the message names the entity, current state, and
 * rejected event.
 * </p>
 *
 * {@snippet :
 *
 * // Driving POST /orders/{id}/ship while the order is still DRAFT:
 * throw new TransitionRejectedException("Order cannot 'ship' from state DRAFT");
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class TransitionRejectedException extends BaseException {

    /**
     * Fixed {@code BaseException#getCode()} value carried by every
     * instance — surfaced as the RFC 9457 {@code title} member of the
     * problem-detail body.
     */
    public static final String TRANSITION_REJECTED_CODE = "transition_rejected";

    @Serial
    private static final long serialVersionUID = 5_142_886_730_915_204_613L;

    /**
     * Constructs a new {@code TransitionRejectedException} with the given
     * message.
     *
     * @param message the error message naming the entity, current state,
     *                and rejected event.
     */
    public TransitionRejectedException(final String message) {

        this(message, null);
    }

    /**
     * Constructs a new {@code TransitionRejectedException} with the given
     * message and cause.
     *
     * @param message the error message.
     * @param cause   the cause of the exception as a Throwable.
     */
    public TransitionRejectedException(final String message, @Nullable final Throwable cause) {

        super(TRANSITION_REJECTED_CODE, message, cause);
    }
}
