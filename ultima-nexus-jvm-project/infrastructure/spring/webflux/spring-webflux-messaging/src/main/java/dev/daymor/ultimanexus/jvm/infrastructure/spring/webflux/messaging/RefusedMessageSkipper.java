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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;

/**
 * Keeps a reactive consumer alive across a message it refuses.
 *
 * <p>
 * An error reaching the end of a reactive stream cancels the binding's subscription, and the binder's retry and
 * dead-letter handling does not apply to a reactive function. Each message's command therefore runs with its own
 * error handling: a refused or failing message is logged at error level and skipped, and the next message is
 * consumed.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Void> done = RefusedMessageSkipper.consume(messages, dispatcher::onSave, "save");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RefusedMessageSkipper {

    /** Logs each message the consumer refused and skipped. */
    private static final Logger LOG = LoggerFactory.getLogger(RefusedMessageSkipper.class);

    private RefusedMessageSkipper() {

        // Not instantiable
    }

    /**
     * Runs the command for every message, skipping the ones that fail.
     *
     * @param  messages  the inbound messages, never {@code null}.
     * @param  command   the command run for each payload, never {@code null}.
     * @param  operation the operation label written to the log, never {@code null}.
     * @return           a {@code Mono} completing when the stream does, never erroring for a failed message.
     */
    static Mono<Void> consume(
        final Flux<Message<EventMessage>> messages, final Function<EventMessage, Mono<Void>> command,
        final String operation) {

        return messages
            .concatMap(message -> Mono.defer(() -> command.apply(message.getPayload())).onErrorResume(failure -> {

                LOG.error("Reactive {} message refused and skipped", operation, failure);
                return Mono.empty();
            }))
            .then();
    }
}
