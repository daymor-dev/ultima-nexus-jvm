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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.concurrent.Flow;

import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Runs the part of a public flow that would let a caller tell a known address from an unknown one.
 *
 * <p>
 * Registering with a taken address, and asking for a reset for an address nobody holds, must look the same from
 * outside: same status, same body, same time. The flows therefore answer once the request is validated and run
 * the rest (the lookups, the writes, the mail) here, after the response. The work is bounded by the scheduler's
 * queue, and a failure is logged without the address, because a reply cannot carry it to the caller.
 * </p>
 *
 * {@snippet :
 *
 * BackgroundWork background = BackgroundWork.detached();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface BackgroundWork {

    /**
     * Starts work and returns at once.
     *
     * @param work the work; the implementation subscribes to it.
     */
    void start(Flow.Publisher<Void> work);

    /**
     * Work that runs on the bounded elastic scheduler after the caller was answered.
     *
     * {@snippet :
     *
     * BackgroundWork detached = BackgroundWork.detached();
     * }
     *
     * @return the background runner used in production.
     */
    static BackgroundWork detached() {

        final System.Logger logger = System.getLogger(BackgroundWork.class.getName());

        return work -> ReactorFlow.toMono(work)
            .subscribeOn(Schedulers.boundedElastic())
            .subscribe(done -> {}, failure -> {

                logger.log(System.Logger.Level.WARNING,
                    "Work after an account request failed ({0}); the caller was already answered.",
                    failure.getClass().getName());
                logger.log(System.Logger.Level.DEBUG, "Details of the failure.", failure);
            });
    }
}
