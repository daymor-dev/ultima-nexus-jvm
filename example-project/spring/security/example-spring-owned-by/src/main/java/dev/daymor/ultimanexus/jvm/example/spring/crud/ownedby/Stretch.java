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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * One stretch of a {@link Trail}, written through jOOQ.
 *
 * {@snippet :
 *
 * Stretch stretch = new Stretch(null, "A1", 0, null);
 * }
 *
 * @param  id       The unique identifier.
 * @param  label    The stretch label.
 * @param  position The place of the stretch at its trail, from {@code 0}, set from its index in the request.
 * @param  trail    The trail the stretch belongs to.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto
@GenerateStack
@PersistJooq
@Secured(readRoles = "USER", writeRoles = "USER")
@Queryable(filterable = true)
public record Stretch(
    @Nullable UUID id, String label, @Nullable Integer position,

    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = {
        RelationshipFeature.FIND, RelationshipFeature.SUB_RESOURCE
    }) @Nullable Trail trail){
}
