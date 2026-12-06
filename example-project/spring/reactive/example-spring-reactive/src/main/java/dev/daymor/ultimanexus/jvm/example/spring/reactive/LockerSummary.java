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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;

/**
 * The slim view of a {@link Locker}: its id and label, without the zone or the owner.
 *
 * <p>
 * Served by the reactive named-projection endpoints {@code GET /lockers/summaries} and
 * {@code GET /lockers/{id}/summary}. The query selects only these two columns, and only the caller's own rows.
 * </p>
 *
 * {@snippet :
 *
 * LockerSummary summary = new LockerSummary(UUID.randomUUID(), "L-1");
 * }
 *
 * @param  id    The unique identifier; a cursor page needs it.
 * @param  label The locker label.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record LockerSummary(UUID id, String label) implements Projection<LockerEntity> {}
