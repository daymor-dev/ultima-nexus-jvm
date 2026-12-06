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

import dev.daymor.ultimanexus.jvm.annotation.CallHttp;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record that keeps a relational store for its business rules while each
 * persisted write is also forwarded to a downstream HTTP service.
 *
 * <p>
 * {@link PersistJpa} keeps the full CRUD JPA store, and {@link CallHttp} adds an
 * outbound call that runs around the persisted write: on {@code save} the
 * entity is persisted and then sent to the {@code logistics} service through the
 * vendor-neutral {@code HttpClientPort} — {@code POST /shipments} on save,
 * {@code PUT /shipments/{id}} on update, {@code DELETE /shipments/{id}} on
 * delete — in the same write transaction, so a failing downstream call rolls
 * the persisted write back. The service name is logical: its base URL is
 * configured at runtime under
 * {@code ultima-nexus.http.services.logistics.base-url}.
 * </p>
 *
 * {@snippet :
 *
 * Shipment shipment = Shipment.builder().tracking("Z-1").build();
 * }
 *
 * @param  id       The unique identifier, assigned by the store.
 * @param  tracking The tracking reference (non-nullable).
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@CallHttp(service = "logistics", path = "/shipments")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Shipment(@Nullable UUID id, String tracking) {}
