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
import java.util.function.Supplier;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Calls a port only when the step is reached.
 *
 * <p>
 * A flow is a chain of steps in which a later step must see what an earlier one wrote. A port is a hook an
 * application implements, and an implementation that does its work when the method is called, rather than when the
 * publisher is subscribed to, would run a later step before an earlier one. Calling the port inside the chain makes
 * the order independent of how the port is written.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Account> found = first.then(Lazily.mono(() -> directory.findByEmail(email)));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class Lazily {

    private Lazily() {

        // Not instantiable
    }

    static <T> Mono<T> mono(final Supplier<? extends Flow.Publisher<T>> source) {

        return Mono.defer(() -> ReactorFlow.toMono(source.get()));
    }
}
