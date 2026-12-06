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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Waits for the publishers the tests get back, for a bounded time.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class Publishers {

    /** How long a test waits for a publisher. */
    private static final Duration WAIT = Duration.ofSeconds(30);

    private Publishers() {

        // Not instantiable
    }

    static <T> T await(final Flow.Publisher<T> publisher) {

        return ReactorFlow.toMono(publisher).block(WAIT);
    }

    static <T> Throwable failureOf(final Flow.Publisher<T> publisher) {

        return ReactorFlow.toMono(publisher).then(Mono.<Throwable>empty()).onErrorResume(Mono::just).block(WAIT);
    }
}
