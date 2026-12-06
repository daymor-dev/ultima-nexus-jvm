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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.owned;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.UiField;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A bookmark, which is always kept in a {@link Notebook}.
 *
 * <p>
 * The notebook is a to-one relationship that is not {@code @Nullable}, so the generated Vaadin and htmx forms mark
 * the picker as required and ask for a choice before they submit, and a submission without one is refused.
 * </p>
 *
 * {@snippet :
 *
 * Bookmark docs = Bookmark.builder().url("https://example.com/docs").notebook(errands).build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateFrontend
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
public class Bookmark implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The address bookmarked. */
    @NotBlank
    private final String url;

    /** The subject the bookmark belongs to; {@code null} means shared. */
    @Nullable
    private final String owner;

    /** The notebook the bookmark is kept in; every bookmark has one. */
    @UiField(optionLabel = "title")
    @Relationship(type = RelationshipType.MANY_TO_ONE)
    private final Notebook notebook;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Bookmark bookmark)) {

            return false;
        }
        return id != null && Objects.equals(id, bookmark.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
