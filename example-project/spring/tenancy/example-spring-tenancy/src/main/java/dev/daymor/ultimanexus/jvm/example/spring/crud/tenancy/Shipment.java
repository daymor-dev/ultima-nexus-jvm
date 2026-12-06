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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A tenant-scoped shipment served over gRPC.
 *
 * <p>
 * {@code @ExposeGrpc} publishes {@code ShipmentService} instead of a REST surface. The tenancy runtime binds each
 * call's tenant from the {@code x-tenant-id} metadata key (the configured tenant header, in the lower case gRPC
 * metadata takes) around every callback of the call, so the generated service confines each procedure to the
 * caller's tenant exactly as a REST request is confined: another tenant's shipment is {@code NOT_FOUND}, a
 * listing streams only the caller's tenant, and a call naming no tenant is refused with
 * {@code INVALID_ARGUMENT}.
 * </p>
 *
 * {@snippet :
 *
 * Shipment shipment = new Shipment(null, "TRK-1");
 * }
 *
 * @param  id       The unique identifier, assigned on create.
 * @param  tracking The carrier's tracking number.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped
@ExposeGrpc
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Shipment(@Nullable UUID id, String tracking) {}
