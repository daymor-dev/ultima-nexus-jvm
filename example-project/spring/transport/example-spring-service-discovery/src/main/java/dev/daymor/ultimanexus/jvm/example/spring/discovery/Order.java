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

package dev.daymor.ultimanexus.jvm.example.spring.discovery;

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
 * Order entity showcasing service discovery in isolation.
 *
 * <p>
 * {@link CallHttp} names the {@code billing} service rather than an address.
 * At runtime that name is handed to the active service resolver, which
 * answers with a live instance and spreads calls across the fleet — the
 * example configures two, so consecutive writes reach different instances
 * without a line of code knowing where either one is.
 * </p>
 *
 * {@snippet :
 *
 * Order order = new Order(null, "ORD-1");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The order reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@CallHttp(service = "billing", path = "/invoices")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Order(@Nullable UUID id, String reference) {}
