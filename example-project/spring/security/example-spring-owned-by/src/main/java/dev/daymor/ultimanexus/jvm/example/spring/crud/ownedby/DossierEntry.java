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
import dev.daymor.ultimanexus.jvm.annotation.OwnedThrough;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A note hanging off a {@link Dossier}, owned through it.
 *
 * <p>
 * The note has no owner of its own: a subject reads it when they may read its {@link Dossier}, which includes the
 * parent's read grants, and adds, changes or removes one only on a parent that is theirs.
 * </p>
 *
 * @param  id      The unique identifier.
 * @param  text    The text (non-nullable).
 * @param  dossier The parent the note belongs to.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack
@GenerateDto
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedThrough("dossier")
public record DossierEntry(
    @Nullable UUID id, String text, @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Dossier dossier)
    implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
