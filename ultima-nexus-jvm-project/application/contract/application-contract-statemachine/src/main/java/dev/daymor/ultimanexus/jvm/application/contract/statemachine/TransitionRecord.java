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

package dev.daymor.ultimanexus.jvm.application.contract.statemachine;

import java.io.Serializable;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * One audit entry describing a committed lifecycle transition, handed to a
 * {@link TransitionHistoryPort} when an entity declares
 * {@code @StateMachine(history = true)}.
 *
 * <p>
 * The record is vendor-neutral: it carries only the entity's identifier,
 * the source and target state names, the event that drove the change, the
 * moment it occurred, and the optional acting principal. Whatever store the
 * configured {@link TransitionHistoryPort} writes to — a relational table,
 * an append-only log, an external audit service — receives the same shape.
 * </p>
 *
 * {@snippet :
 *
 * TransitionRecord record
 *     = new TransitionRecord("Order", orderId, "DRAFT", "SUBMITTED", "submit", Instant.now(), "alice");
 *
 * historyPort.record(record);
 * }
 *
 * @param  entityType the transitioned entity's logical type name (its
 *                    simple name), discriminating the shared audit log.
 * @param  entityId   the transitioned entity's identifier.
 * @param  fromState  the source state constant name.
 * @param  toState    the target state constant name.
 * @param  event      the event that drove the transition.
 * @param  occurredAt the moment the transition committed.
 * @param  actor      the acting principal, or {@code null} when unknown.
 * @author            Malcolm Rozé
 * @see               TransitionHistoryPort
 * @since             0.9.0
 */
public record TransitionRecord(
    String entityType, Serializable entityId, String fromState, String toState, String event, Instant occurredAt,
    @Nullable String actor) {}
