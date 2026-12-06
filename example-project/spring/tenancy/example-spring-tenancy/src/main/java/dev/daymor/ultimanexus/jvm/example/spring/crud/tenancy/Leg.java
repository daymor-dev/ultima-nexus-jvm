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

import jakarta.validation.constraints.NotBlank;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * One leg of a {@link Trip}, reachable over REST, the command line and broker messages.
 *
 * @param  id   The unique identifier.
 * @param  stop Where the leg ends.
 * @param  trip The trip the leg belongs to.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack
@GenerateDto
@TenantScoped
@ExposeRest
@ExposeCli(command = "leg")
@ExposeMessaging
public record Leg(
    @Nullable UUID id, @NotBlank String stop,

    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Trip trip) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
