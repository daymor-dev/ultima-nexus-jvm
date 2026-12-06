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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyreactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A berth of a tenant, looked up over reactive messaging by its code.
 *
 * <p>
 * The lookup request carries the tenant the read runs under, and the reply of a code held by another tenant's berth is
 * the not-found reply an absent code gets, so the reply never confirms that another tenant's berth exists. The code is
 * unique within a tenant.
 * </p>
 *
 * {@snippet :
 *
 * // request to berthFindByBusinessKey-in-0: payload {"code":"B-12"}, tenant "acme"
 * // reply on berthFindByBusinessKey-out-0: FOUND with the berth, or NOT_FOUND
 * }
 *
 * @param  id    The unique identifier.
 * @param  code  The code the berth is looked up by, unique within the tenant.
 * @param  label A free-text label.
 * @author       Malcolm Rozé
 * @see          Depot
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@TenantScoped
@PersistR2dbc
@GenerateMigration
@ExposeReactiveMessaging
public record Berth(@Nullable UUID id, @BusinessKey String code, String label) {}
