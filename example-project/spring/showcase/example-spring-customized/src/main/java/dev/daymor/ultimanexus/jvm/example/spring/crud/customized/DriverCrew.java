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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * The owner side of a message-driven many-to-many link to {@link LoadingTeam}.
 *
 * <p>
 * {@link ExposeMessaging} routes the entity over messaging instead of
 * HTTP, and the {@code @Relationship(generate = LINK)} many-to-many
 * association makes the framework generate a link service. Together they
 * produce a {@code driverCrewSquadsLink} and a {@code driverCrewSquadsUnlink}
 * consumer in {@code DriverCrewMessageConsumers}: each carries the owner id (in
 * the message id) and the target id (in the payload), materialises both
 * by id, and drives the same idempotent link service a REST
 * {@code PUT /{id}/loading-teams/{targetId}} endpoint would — the message-driven
 * peer of the link sub-resource. Persistence stays the default JPA
 * output, so the messages drive real join-table writes with no HTTP
 * surface.
 * </p>
 *
 * {@snippet :
 *
 * DriverCrew driverCrew = DriverCrew.builder().name("bridge").build();
 * }
 *
 * @param  id           The unique identifier.
 * @param  name         The driverCrew name.
 * @param  loadingTeams The linked loadingTeams (many-to-many, link-only).
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeMessaging(destination = "driverCrew")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record DriverCrew(
    @Nullable UUID id, String name,
    @Relationship(type = RelationshipType.MANY_TO_MANY, generate = RelationshipFeature.LINK)
    @Nullable Set<LoadingTeam> loadingTeams) {

}
