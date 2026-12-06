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
 * RabbitMQ event delivery backend.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.event.rabbitmq.RabbitEventPublisher}
 * fulfils the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort}
 * by flattening each domain event to the shared
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage}
 * and sending it through Spring Boot's auto-configured
 * {@code RabbitTemplate} to a configurable exchange, with a routing key
 * of {@code <entityType>.<change>} so consumers can bind by entity type,
 * change kind, or both.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.event.rabbitmq;

import org.jspecify.annotations.NullMarked;
