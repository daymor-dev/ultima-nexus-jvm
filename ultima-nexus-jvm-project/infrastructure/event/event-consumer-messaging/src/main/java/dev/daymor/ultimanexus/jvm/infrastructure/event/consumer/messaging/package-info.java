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
 * Broker-neutral runtime for message-driven input — a broker message
 * drives a write use case, the peer of the REST controller.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.MessageCommandDispatcher}
 * turns an inbound
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage}
 * into the matching save / update / delete call on the entity's input
 * ports, rebuilding the model through the application's chosen
 * serializer via
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.DefaultInboundEventMessageMapper}.
 * No transport type appears here: the generated per-operation consumer
 * beans unwrap the message and delegate to the dispatcher, so the same
 * logic serves any Spring Cloud Stream binder (Kafka or RabbitMQ),
 * chosen at runtime by dependency and configuration.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging;

import org.jspecify.annotations.NullMarked;
