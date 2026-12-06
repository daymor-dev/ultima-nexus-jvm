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

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * Trail entity showcasing a parent stored together with its children on jOOQ.
 *
 * <p>
 * {@code CREATE_WITH_CHILDREN} on {@code stretches} generates
 * {@code POST /api/trails/with-stretches}: one transaction stores the trail and then
 * each {@link Stretch} through the stretch's own service. {@code orderBy = "position"}
 * stores each stretch with its index in the request and lists a trail's stretches in
 * that order.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/trails/with-stretches {"trail":{"name":"Ridge"},"stretches":[{"label":"A1"},{"label":"A2"}]}
 * // -> 201, the trail and both stretches, positions 0 and 1
 * }
 *
 * @param  id        The unique identifier.
 * @param  name      The trail name.
 * @param  stretches The stretches of the trail, created together with it.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto
@GenerateStack
@PersistJooq
@Secured(readRoles = "USER", writeRoles = "USER")
public record Trail(
    @Nullable UUID id, String name,

    @Relationship(type = RelationshipType.ONE_TO_MANY, mappedBy = "trail", orderBy = "position", generate = {
        RelationshipFeature.FIND, RelationshipFeature.CREATE_WITH_CHILDREN
    }) @Nullable Set<Stretch> stretches){
}
