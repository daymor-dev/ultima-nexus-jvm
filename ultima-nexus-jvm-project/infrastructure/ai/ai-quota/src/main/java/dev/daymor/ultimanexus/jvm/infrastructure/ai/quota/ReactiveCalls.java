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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Duration;
import java.util.concurrent.Flow;

import reactor.adapter.JdkFlowAdapter;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;

/**
 * Bridges a reactive port's single answer onto the blocking call the governor runs on its bounded-elastic scheduler.
 *
 * {@snippet :
 *
 * AiResponse<String> answer = ReactiveCalls.first(reactiveCompletion.complete(prompt));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveCalls {

    private ReactiveCalls() {

        // Not instantiable
    }

    /**
     * Waits for the first element of a publisher.
     *
     * @param  publisher the reactive port's answer.
     * @param  <T>       the answer type.
     * @return           the first element.
     */
    static <T> T first(final Flow.Publisher<T> publisher) {

        return first(publisher, CallBlocking.defaultTimeout());
    }

    /**
     * Waits for the first element of a publisher, for at most the given time.
     *
     * @param  publisher                                                                    the reactive port's answer.
     * @param  timeout                                                                      the longest to wait.
     * @param  <T>                                                                          the answer type.
     * @return                                                                              the first element.
     * @throws dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException
     *                                                                                      when no element arrives
     *                                                                                      within the timeout.
     */
    static <T> T first(final Flow.Publisher<T> publisher, final Duration timeout) {

        final T answer
            = CallBlocking.await("the reactive AI port", JdkFlowAdapter.flowPublisherToFlux(publisher).next(), timeout);

        if (answer == null) {

            throw new IllegalStateException("The reactive AI port completed without an answer.");
        }
        return answer;
    }
}
