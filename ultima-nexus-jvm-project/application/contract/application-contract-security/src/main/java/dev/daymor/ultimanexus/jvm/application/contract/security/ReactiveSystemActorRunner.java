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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.concurrent.Flow;
import java.util.function.Supplier;

/**
 * Runs reactive work as a declared {@link SystemActor}.
 *
 * <p>
 * The actor is bound to the subscription of the returned publisher, so every
 * generated reactive service called from the work, through its ordinary unscoped
 * operations, applies the actor's roles, owner and shared-write rules.
 * The work is assembled at subscription, never earlier. The entry is logged on the
 * {@code dev.daymor.ultimanexus.jvm.audit.system-actor} logger. The publisher fails
 * when a person is already the acting principal of the subscription.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveSystemActorRunner runner = injectedBean;
 *
 * Flow.Publisher<Tag> saved = runner.as("tagger", () -> tagService.save(new Tag(null, "rock", null)));
 * }
 *
 * @author Malcolm Rozé
 * @see    SystemActorRunner
 * @since  0.9.0
 */
public interface ReactiveSystemActorRunner {

    /**
     * Returns a publisher running the work as the named actor.
     *
     * @param  <T>       the element type
     * @param  actorName the name of a declared actor
     * @param  work      assembles the publisher to run as the actor
     * @return           the publisher
     */
    <T> Flow.Publisher<T> as(String actorName, Supplier<? extends Flow.Publisher<T>> work);
}
