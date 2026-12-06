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

import java.util.Set;
import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A tenant-scoped trip created together with its legs from a command line or a broker message.
 *
 * <p>
 * {@code CREATE_WITH_CHILDREN} on {@code legs} generates the endpoint
 * {@code POST /api/trips/with-legs}, and because {@link Leg} carries the command line and messaging inputs, also the
 * {@code leg create-trip-with-legs} command and the {@code tripWithLegsCreate} consumer. Each stores the trip and its
 * legs in one transaction, under the tenant the command or the message names.
 * </p>
 *
 * {@snippet :
 *
 * // leg create-trip-with-legs --tenant acme --body '{"trip":{"name":"Kyoto"},"legs":[{"stop":"Osaka"}]}'
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The trip name.
 * @param  legs The legs of the trip, created together with it.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@TenantScoped
public record Trip(
    @Nullable UUID id, String name,

    @Relationship(
        type = RelationshipType.ONE_TO_MANY,
        mappedBy = "trip",
        generate = RelationshipFeature.CREATE_WITH_CHILDREN)
    @Nullable Set<Leg> legs) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
