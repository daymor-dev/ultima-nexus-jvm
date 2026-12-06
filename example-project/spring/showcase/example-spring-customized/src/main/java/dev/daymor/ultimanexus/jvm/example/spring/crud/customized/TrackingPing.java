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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record that keeps a relational store for its business rules while each
 * persisted write also publishes a domain event.
 *
 * <p>
 * {@link PersistJpa} keeps the full CRUD JPA store, and
 * {@link ExposeMessaging}{@code (direction = "OUTBOUND")} adds a domain-event
 * publish that runs around the persisted write: on {@code save} the entity is
 * persisted and then a {@code TrackingPingCreatedEvent} is published through the
 * vendor-neutral {@code EventPublisherPort} in the same write transaction
 * (likewise {@code TrackingPingUpdatedEvent} / {@code TrackingPingDeletedEvent}). An
 * {@code AFTER_COMMIT} consumer therefore observes only committed changes,
 * while the row itself is durably persisted.
 * </p>
 *
 * {@snippet :
 *
 * TrackingPing trackingPing = TrackingPing.builder().reading("72").build();
 * }
 *
 * @param  id      The unique identifier, assigned by the store.
 * @param  reading The sampled reading (non-nullable).
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@ExposeMessaging(destination = "trackingPing", direction = "OUTBOUND")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record TrackingPing(@Nullable UUID id, String reading) {}
