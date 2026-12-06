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

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.Export;
import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;
import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.ExposeStream;
import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A booking reached over every surface a tenant-scoped entity can use.
 *
 * <p>
 * {@code @TenantScoped} confines a booking to the tenant that made it on each surface: the change feed, the CSV
 * download, the typed client, GraphQL, the command line, broker messages and the generated frontend all read and write
 * only the active tenant's rows. Its generated suites run as one tenant on every one of those surfaces and prove
 * another tenant cannot read, replace, delete or list what it stores.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/bookings/export.csv with X-Tenant-Id: acme downloads acme's bookings only
 * }
 *
 * @param  id    the identifier, assigned on save.
 * @param  guest the guest the booking is for.
 * @author       Malcolm Rozé
 * @see          Note
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@GenerateFrontend
@TenantScoped
@Events
@Queryable
@ExposeRest
@ExposeStream
@Export(formats = ExportFormat.CSV)
@GenerateClient(service = "booking")
@ExposeGraphQl
@ExposeCli(command = "booking")
@ExposeMessaging
public record Booking(@Nullable UUID id, String guest) {}
