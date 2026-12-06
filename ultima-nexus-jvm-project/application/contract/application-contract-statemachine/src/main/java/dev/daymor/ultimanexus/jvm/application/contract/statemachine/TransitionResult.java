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

package dev.daymor.ultimanexus.jvm.application.contract.statemachine;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The outcome of evaluating a lifecycle event against an entity's
 * {@link TransitionTable} and guard predicate.
 *
 * <p>
 * A {@linkplain #accepted(Enum) accepted} result carries the new state the
 * entity moves to; a {@linkplain #rejected(String) rejected} result
 * carries a human-readable reason the transition was refused — no
 * transition is declared from the current state for the event, or the
 * guard predicate returned {@code false}. The generated use case returns
 * this neutral value; the transport adapter renders an accepted result as
 * the updated resource and a rejected result as an HTTP 409 problem
 * detail.
 * </p>
 *
 * {@snippet :
 * TransitionResult<OrderStatus> result = ...;
 *
 * if (result.isAccepted()) {
 *
 *     OrderStatus moved = result.newState();
 * } else {
 *
 *     String why = result.reason();
 * }
 * }
 *
 * @param  <S>      the entity's business state enum type.
 * @param  newState the state the entity moves to when accepted, or
 *                  {@code null} when rejected.
 * @param  reason   the rejection reason when rejected, or {@code null}
 *                  when accepted.
 * @author          Malcolm Rozé
 * @see             TransitionTable
 * @since           0.9.0
 */
public record TransitionResult<S extends Enum<S>>(@Nullable S newState, @Nullable String reason) {

    /**
     * Creates an accepted result carrying the new state.
     *
     * @param  newState the state the entity moves to, never {@code null}.
     * @param  <S>      the state enum type.
     * @return          an accepted result.
     */
    public static <S extends Enum<S>> TransitionResult<S> accepted(final S newState) {

        Objects.requireNonNull(newState, "newState");
        return new TransitionResult<>(newState, null);
    }

    /**
     * Creates a rejected result carrying the reason.
     *
     * @param  reason the reason the transition was refused, never
     *                {@code null}.
     * @param  <S>    the state enum type.
     * @return        a rejected result.
     */
    public static <S extends Enum<S>> TransitionResult<S> rejected(final String reason) {

        Objects.requireNonNull(reason, "reason");
        return new TransitionResult<>(null, reason);
    }

    /**
     * Returns whether the transition was accepted.
     *
     * @return {@code true} when accepted.
     */
    public boolean isAccepted() {

        return newState != null;
    }
}
