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

import java.util.concurrent.Flow;

/**
 * Reactive peer of {@link TransitionHandler}: a side effect that belongs to one transition of a reactive
 * {@code @StateMachine} entity and commits or rolls back with it.
 *
 * <p>
 * Declare a Spring bean implementing this interface and name it in
 * {@code @Transition(handler = "beanName")}. The generated reactive use case subscribes to the returned
 * publisher after the new state is written, inside the transition's transaction: reactive writes the handler
 * makes join that transaction, and an error signal rolls the whole transition back.
 * </p>
 *
 * {@snippet :
 *
 * @Component("applySuggestion")
 * class ApplySuggestion implements ReactiveTransitionHandler<SuggestionEntity> {
 *
 *     public Flow.Publisher<Void> handle(TransitionContext<SuggestionEntity> context) {
 *
 *         return ReactorFlow.toFlow(artists.rename(context.after()).then());
 *     }
 * }
 * }
 *
 * @param  <M> the entity type the handler accompanies.
 * @author     Malcolm Rozé
 * @see        TransitionHandler
 * @since      0.9.0
 */
@FunctionalInterface
public interface ReactiveTransitionHandler<M> {

    /**
     * Runs the transition's side effect inside its transaction.
     *
     * @param  context the entity before and after the transition, and the event.
     * @return         a publisher that completes empty once the effect is done, or signals the error that
     *                 rolls the transition back.
     */
    Flow.Publisher<Void> handle(TransitionContext<M> context);
}
