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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector;

import java.util.concurrent.Callable;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Runs a blocking call as a cold publisher on Reactor's bounded-elastic
 * scheduler.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactorBridge {

    private ReactorBridge() {

        // Not instantiable
    }

    static <T> Flow.Publisher<T> call(final Callable<T> call) {

        return ReactorFlow.toFlow(Mono.fromCallable(call).subscribeOn(Schedulers.boundedElastic()));
    }
}
