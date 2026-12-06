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
 * Vendor-neutral domain-event contracts.
 *
 * <p>
 * Defines the framework-agnostic event surface the infrastructure
 * layer implements and the generated service layer reads:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent}
 * (the immutable entity-snapshot carrier),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort}
 * (the single outbound publish seam),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventType}
 * (created / updated / deleted), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventPhase}
 * (the transaction boundary for delivery). For external delivery it
 * adds
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage}
 * (the serialized, vendor-neutral wire shape) and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper}
 * (the seam that flattens an event into that shape), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EventMessagePublisher}
 * (the seam that sends an already-flattened message — what the
 * transactional outbox relay forwards through), plus
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.EntityTypeNames}
 * (the one derivation of the declared entity name from the class an event
 * carries). No type here depends on
 * Spring, a broker client, or the persistence layer.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.event;

import org.jspecify.annotations.NullMarked;
