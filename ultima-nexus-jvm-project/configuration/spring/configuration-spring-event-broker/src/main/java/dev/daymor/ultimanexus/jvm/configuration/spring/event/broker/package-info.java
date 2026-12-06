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
 * Auto-configuration selecting the domain-event delivery backend.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.event.broker.EventBackendAutoConfig}
 * reads {@code ultima-nexus.events.backend} and wires the matching
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort}
 * — the transactional outbox, Kafka, or RabbitMQ — leaving the
 * in-process Spring publisher as the default. The shared
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper}
 * is registered so every broker serializes payloads through the
 * application's chosen serializer. Each broker lives in a nested
 * configuration guarded by {@code @ConditionalOnClass}, so the context
 * starts cleanly when a driver is absent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.event.broker;

import org.jspecify.annotations.NullMarked;
