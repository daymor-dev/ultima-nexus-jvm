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
 * Transactional-outbox event delivery backend.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.EventOutboxPublisher}
 * persists each domain event to the {@code un_event_outbox} table
 * inside the write transaction, so the event is committed atomically
 * with the data change.
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxRelay}
 * polls unprocessed rows on a schedule, forwards each to the delegate
 * broker, and marks it processed — giving at-least-once delivery
 * without a distributed transaction between the database and the
 * broker.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.event.outbox;

import org.jspecify.annotations.NullMarked;
