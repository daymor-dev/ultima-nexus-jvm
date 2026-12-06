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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschema;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A shipment dispatched from a branch, persisted through Spring Data JDBC.
 *
 * <p>
 * The branch it names must be one of the caller's tenant: the generated adapter looks it up in the tenant's own
 * schema before the shipment is stored, and answers another tenant's branch as a missing one.
 * </p>
 *
 * @param  id     the identifier, allocated on create.
 * @param  label  what is shipped.
 * @param  branch the branch it leaves from.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@TenantScoped(strategy = "SCHEMA")
@PersistJdbc
@GenerateMigration
@ExposeRest
public record Shipment(
    @Nullable UUID id, String label, @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Branch branch) {}
