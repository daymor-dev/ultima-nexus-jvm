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

/**
 * Reactive message-driven input runtime: turns inbound broker messages
 * into reactive write use cases over the entity's reactive input ports.
 *
 * <p>
 * The reactive peer of
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging}.
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging.ReactiveMessageCommandDispatcher}
 * maps an {@code EventMessage} to the matching reactive use case and
 * returns a {@code Mono}, so a generated Spring Cloud Stream
 * {@code Function<Flux<Message<EventMessage>>, Mono<Void>>} binding drives
 * it without blocking the event loop. {@code ReactivePatchCommandDispatcher} and
 * {@code ReactiveBulkCommandDispatcher} do the same for the merge patch and the body-driven bulk operations,
 * and {@code ReactiveInboundActing} gives them the message's tenant, the configured principal and, for an owned
 * entity, the principal's ownership scope. The package depends only on the
 * neutral event contract, the reactive input ports, and Project Reactor —
 * the broker is a runtime binder choice, named nowhere in this code.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import org.jspecify.annotations.NullMarked;
