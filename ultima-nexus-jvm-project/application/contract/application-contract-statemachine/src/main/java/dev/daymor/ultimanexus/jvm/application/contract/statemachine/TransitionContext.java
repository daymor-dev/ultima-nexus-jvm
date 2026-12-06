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

import org.jspecify.annotations.Nullable;

/**
 * What a {@link TransitionHandler} (or {@link ReactiveTransitionHandler}) is told about the transition it
 * accompanies.
 *
 * <p>
 * The handler runs after the new state is written and before the transition commits, so it sees both
 * the row as it was loaded ({@code before}) and as it was written ({@code after}).
 * </p>
 *
 * {@snippet :
 *
 * TransitionContext<Order> context = new TransitionContext<>(before, after, "submit", "alice");
 *
 * String who = context.caller();
 * }
 *
 * @param  <M>    the entity type.
 * @param  before the entity as it was loaded, in the source state.
 * @param  after  the entity as it was written, in the target state.
 * @param  event  the transition event that moved it.
 * @param  caller the authenticated subject that drove the transition, {@code null} when none is known: an
 *                anonymous or system-run call, or a reactive entity that is not owned (a reactive owned entity
 *                reports the subject its ownership scope is bound to).
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record TransitionContext<M>(M before, M after, String event, @Nullable String caller) {

    /**
     * Creates a context whose caller is not known.
     *
     * @param before the entity as it was loaded.
     * @param after  the entity as it was written.
     * @param event  the transition event that moved it.
     */
    public TransitionContext(final M before, final M after, final String event) {

        this(before, after, event, null);
    }
}
