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

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Folder entity showcasing an owned entity whose rows reference each other.
 *
 * <p>
 * A folder may sit inside another folder of the same owner. Erasing the owner's data
 * must remove every folder although the database refuses to delete a folder that
 * another one still points at, so the generated eraser detaches the {@code parent}
 * reference of the owner's folders before it deletes them. The entity precedes no other
 * owned entity: rows of one entity referencing each other are not an ordering between
 * entities.
 * </p>
 *
 * {@snippet :
 *
 * // erasure.eraseAll("alice") removes alice's folders, nested ones included, and bob's stay
 * }
 *
 * @param  id     The unique identifier.
 * @param  title  The folder name (non-nullable).
 * @param  owner  The subject the folder belongs to; {@code null} means shared.
 * @param  parent The folder this one sits in; {@code null} at the top.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Folder(
    @Nullable UUID id, String title, @Nullable String owner,
    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Folder parent) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
