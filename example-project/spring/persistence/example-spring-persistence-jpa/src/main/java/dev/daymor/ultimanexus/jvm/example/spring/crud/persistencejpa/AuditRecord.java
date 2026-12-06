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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejpa;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistOnly;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * An audit row the application writes and no client may read.
 *
 * <p>
 * {@link PersistOnly} is the point of this entity. {@link GenerateStack} would
 * otherwise apply a REST input adapter, because every other input kind is also a
 * transport — so without this marker an entity cannot be stored by the framework
 * unless it is reachable from somewhere. An audit trail a caller can list, edit
 * or delete is not an audit trail.
 * </p>
 *
 * <p>
 * The entity, its output port, its repository and its service are generated as
 * usual; no controller, no client and no frontend are. Naming {@code @PersistOnly}
 * alongside an explicit {@code @Expose*} is a compile error, because the two
 * statements contradict each other.
 * </p>
 *
 * <p>
 * This is stronger than a locked-down endpoint: a secured endpoint is still an
 * endpoint, and its generated write path still accepts every field the entity
 * declares. An entity with no transport cannot be reached wrongly because it
 * cannot be reached at all.
 * </p>
 *
 * {@snippet :
 *
 * AuditRecord record = new AuditRecord(null, "ledger-created:REF-001", "system");
 * }
 *
 * @param  id    The unique identifier.
 * @param  event What happened, unique so one occurrence is recorded once.
 * @param  actor Who or what caused it.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@PersistOnly
public record AuditRecord(@Nullable UUID id, @Unique String event, String actor) {}
