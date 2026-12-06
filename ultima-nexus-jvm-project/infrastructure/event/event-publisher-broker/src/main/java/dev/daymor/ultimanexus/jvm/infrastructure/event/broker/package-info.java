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
 * Vendor-neutral broker support shared by every external event
 * backend.
 *
 * <p>
 * Holds the one mapping each broker module reuses:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.event.broker.DefaultEventMessageMapper}
 * flattens an
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent}
 * into the serialized
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage}
 * wire shape, serializing the entity snapshot through the
 * application's chosen
 * {@link dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer}.
 * No broker-client type appears here — Kafka and RabbitMQ publishers,
 * and the outbox relay, depend on this module for the mapping and add
 * only their transport.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.event.broker;

import org.jspecify.annotations.NullMarked;
