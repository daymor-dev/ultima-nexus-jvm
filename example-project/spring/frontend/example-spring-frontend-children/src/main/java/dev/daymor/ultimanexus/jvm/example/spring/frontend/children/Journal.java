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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.children;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.ListView;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A journal whose entries are an ordered list, edited in place, and that belongs to the person who wrote it.
 *
 * <p>
 * The same editor as a {@link Checklist}'s, on a parent the caller may not own: the editor is served under the
 * journal's identifier, so it asks the journal's own service for the journal first. A caller who may not read the
 * journal is answered as if it did not exist, and one who may read it but not change it (a shared journal, for a
 * caller who is not an administrator) can see its entries and store none.
 * </p>
 *
 * {@snippet :
 *
 * Journal diary = new Journal(null, "Diary", null, null);
 * }
 *
 * @param  id      The unique identifier.
 * @param  title   The journal's name.
 * @param  owner   The subject the journal belongs to; {@code null} means shared.
 * @param  entries The entries, in the order the journal lists them, edited in place on the journal's form.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateStack
@GenerateDto
@GenerateFrontend
@ListView(columns = "title")
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
public record Journal(
    @Nullable UUID id, @NotBlank String title, @Nullable String owner,

    @Relationship(type = RelationshipType.ONE_TO_MANY, mappedBy = "journal", orderBy = "position", generate = {
        RelationshipFeature.FIND, RelationshipFeature.CHILDREN_EDITOR
    }) @Nullable Set<JournalEntry> entries){
}
