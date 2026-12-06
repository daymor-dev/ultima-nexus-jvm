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

import java.util.function.Supplier;

/**
 * Runs blocking work as a declared {@link SystemActor}.
 *
 * <p>
 * For the duration of the call the actor is the acting principal: every generated
 * service reached from the work resolves its roles and ownership scope from it.
 * The previous state is restored afterwards. The entry is logged on the
 * {@code dev.daymor.ultimanexus.jvm.audit.system-actor} logger.
 * </p>
 *
 * <p>
 * A runner refuses to run while a person is signed in on the calling thread, so
 * code serving a request cannot lift itself into an actor. It is meant for job
 * handlers, which run on worker threads with nobody signed in.
 * </p>
 *
 * {@snippet :
 *
 * SystemActorRunner runner = injectedBean;
 *
 * runner.run("tagger", () -> tagService.save(new Tag(null, "rock", null)));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveSystemActorRunner
 * @since  0.9.0
 */
public interface SystemActorRunner {

    /**
     * Runs the work as the named actor and returns its result.
     *
     * @param  <T>       the result type
     * @param  actorName the name of a declared actor
     * @param  work      the work to run
     * @return           the work's result
     */
    <T> T call(String actorName, Supplier<T> work);

    /**
     * Runs the work as the named actor.
     *
     * @param actorName the name of a declared actor
     * @param work      the work to run
     */
    default void run(final String actorName, final Runnable work) {

        call(actorName, () -> {

            work.run();
            return null;
        });
    }
}
