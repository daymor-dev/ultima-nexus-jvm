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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * A folder of badges, the example of a to-many relationship linked from an offline device.
 *
 * <p>
 * {@code LINK} gives the generated client {@code linkBadges} and {@code unlinkBadges}, and the offline repository the
 * same two functions, queued like any other change: a folder and a badge both created on the device can be linked
 * before the server has seen either.
 * </p>
 *
 * <p>
 * {@code screens = false} is the example of an entity the application gives no generated screens: the state holder and
 * the offline repository are written, the list, detail and form screens and their scaffold are not, because a folder is
 * only ever reached through the badge links.
 * </p>
 *
 * {@snippet :
 *
 * Folder folder = new Folder(null, "favourites", null);
 * }
 *
 * @param  id     the identifier, server-allocated on create.
 * @param  name   what the folder is called.
 * @param  badges the badges in the folder, written through the link endpoints.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateStack
@GenerateClient(service = "folder")
@GenerateFrontend(backends = "compose", offline = true, screens = false)
public record Folder(
    @Nullable UUID id, @NotBlank String name,

    @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND
    }) @Nullable Set<Badge> badges){
}
