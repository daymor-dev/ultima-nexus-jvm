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
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.ReadGrant;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A dossier a subject owns and may open to one named person through a {@link DossierShare}.
 *
 * <p>
 * The owner reads and changes the row. Once the invitee of a share accepted it, they read the row too (read only),
 * and the row is closed to them again as soon as the owner revokes the share or they decline it. While the share is
 * still {@code INVITED} they read the title only, through {@code /previews} and {@code /{id}/preview}. Everybody else
 * gets {@code 404}. The row lives in the JPA store.
 * </p>
 *
 * @param  id    The unique identifier.
 * @param  title The title (non-nullable).
 * @param  owner The subject the row belongs to.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack
@GenerateDto
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(
    value = "owner",
    readableVia = @ReadGrant(
        entity = DossierShare.class,
        targetProperty = "dossier",
        subjectProperty = "invitee",
        whenProperty = "status",
        whenValues = "ACCEPTED",
        previewValues = "INVITED",
        previewFields = "title"))
public record Dossier(@Nullable UUID id, String title, @Nullable String owner) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
