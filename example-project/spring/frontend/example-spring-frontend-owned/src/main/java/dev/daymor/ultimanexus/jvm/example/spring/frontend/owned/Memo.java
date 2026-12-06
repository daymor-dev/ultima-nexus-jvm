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
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.UiField;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Memo entity showcasing a generated frontend that follows row ownership.
 *
 * <p>
 * {@link OwnedBy} narrows every write to the caller's own memos and, for
 * {@code ADMIN}, the shared ones — memos with no owner. {@link GenerateFrontend}
 * renders the entity on both Vaadin and htmx, and both follow the same rule the
 * server applies: a row offers Edit and Delete only to a viewer who may write
 * it, and the owner is never typed into the form. An administrator chooses
 * between <em>Just me</em> and <em>Everyone</em> instead; everyone else's memos
 * are always their own.
 * </p>
 *
 * <p>
 * A memo can be filed in a {@link Notebook}. The forms offer a picker over the notebooks, which are owned too: a
 * viewer is offered, and may choose, only the notebooks they may read. The notebooks can be filtered by their title,
 * so the picker searches them by what is typed rather than listing them all.
 * </p>
 *
 * <p>
 * A memo filed in a notebook can also say which section of it. The section is shown with the notebook, so the forms
 * ask for it only once a notebook is chosen.
 * </p>
 *
 * {@snippet :
 *
 * Memo mine = Memo.builder().text("Buy milk").owner("alice").build();
 *
 * Memo shared = Memo.builder().text("Office closed Monday").build();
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
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public class Memo implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The memo text. */
    @NotBlank
    private final String text;

    /** The subject the memo belongs to; {@code null} means shared. */
    @Nullable
    private final String owner;

    /**
     * The notebook the memo is filed in — a to-one relationship, so the generated Vaadin and htmx forms choose it
     * from the notebooks the viewer may read, each shown by its title.
     */
    @UiField(optionLabel = "title")
    @Relationship(type = RelationshipType.MANY_TO_ONE)
    @Nullable
    private final Notebook notebook;

    /**
     * The section of the notebook the memo is filed under. It means something only within a notebook, so the Vaadin
     * and htmx forms show it once a notebook is chosen and store nothing for it until then.
     */
    @UiField(shownWith = "notebook")
    @Nullable
    private final String section;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Memo memo)) {

            return false;
        }
        return id != null && Objects.equals(id, memo.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
