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

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.Unique;

/**
 * A carrier serving lanes, linked many-to-many through a join table that carries no tenant of its own.
 *
 * <p>
 * Both sides of a link are tenant-scoped, so a pair is read, created and removed only when the carrier and the lane
 * are both the caller's tenant's, and the lanes listed for a carrier are the tenant's own.
 * </p>
 *
 * @param  id    the identifier, allocated on create.
 * @param  name  the carrier's name, unique within its tenant.
 * @param  lanes the lanes the carrier serves.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped
@PersistR2dbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeReactiveRest
public record Carrier(
    @Nullable UUID id, @Unique String name, @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND
    }) @Nullable Set<Lane> lanes){
}
