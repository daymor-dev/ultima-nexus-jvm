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

/**
 * A side effect that belongs to one transition of a blocking {@code @StateMachine} entity and commits or
 * rolls back with it.
 *
 * <p>
 * Declare a Spring bean implementing this interface and name it in
 * {@code @Transition(handler = "beanName")}. The generated use case calls {@link #handle} after the new
 * state is written and before the transition's transaction commits: whatever the handler writes through the
 * same transaction commits with the state change, and an exception it throws rolls the whole transition
 * back, history row and published event included. The transition's own REST route (when it is not
 * {@code internal}), message consumer and in-process use case all run it, so the effect cannot be skipped by
 * choosing another way in.
 * </p>
 *
 * {@snippet :
 *
 * @Component("applySuggestion")
 * class ApplySuggestion implements TransitionHandler<Suggestion> {
 *
 *     public void handle(TransitionContext<Suggestion> context) {
 *
 *         artists.rename(context.after().subjectId(), context.after().proposedValue());
 *     }
 * }
 * }
 *
 * @param  <M> the entity type the handler accompanies.
 * @author     Malcolm Rozé
 * @see        ReactiveTransitionHandler
 * @since      0.9.0
 */
@FunctionalInterface
public interface TransitionHandler<M> {

    /**
     * Runs the transition's side effect inside its transaction.
     *
     * @param context the entity before and after the transition, and the event.
     */
    void handle(TransitionContext<M> context);
}
