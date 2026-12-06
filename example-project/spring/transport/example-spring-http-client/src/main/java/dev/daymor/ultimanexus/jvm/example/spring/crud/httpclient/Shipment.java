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

package dev.daymor.ultimanexus.jvm.example.spring.crud.httpclient;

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
 * Shipment entity showcasing outbound HTTP calls in isolation.
 *
 * <p>
 * {@link CallHttp} weaves an outbound call to the {@code logistics} service
 * around each write through the vendor-neutral {@code HttpClientPort}, its base
 * URL configured in {@code application.properties} — so persisting a shipment
 * also notifies the remote logistics API, with nothing else in the app to
 * distract from the HTTP-client feature.
 * </p>
 *
 * <p>
 * The call runs once the write commits, so a slow or failing logistics service
 * never holds the database transaction open. A call the service refuses is not
 * hidden from the caller: the request answers {@code 502 Bad Gateway} with a
 * problem body, while the committed row stays.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/shipments {"tracking":"TRK-1"} → 201, sent to logistics POST /shipments
 * // POST /api/shipments {"tracking":"REJECT"} → 502, the logistics service answered 503
 * Shipment shipment = new Shipment(null, "TRK-1");
 * }
 *
 * @param  id       The unique identifier.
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
