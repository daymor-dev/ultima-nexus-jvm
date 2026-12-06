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

import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Notebook entity, the owned target a {@link Memo}'s generated picker chooses from.
 *
 * <p>
 * It is {@link OwnedBy} the caller, like the memos, so the picker lists only the notebooks the viewer may read: the
 * form offers them through this entity's own generated service, which applies the same row ownership every read
 * does. A notebook someone else owns is neither offered nor accepted when its identifier is submitted.
 * </p>
 *
 * <p>
 * The title is {@link Queryable filterable}, so the generated forms do not list every notebook in a drop-down: they
 * search the notebooks by what is typed in their title, one bounded page at a time, still through this entity's own
 * generated service and so still only among the notebooks the viewer may read.
 * </p>
 *
 * <p>
 * Deliberately no {@code @GenerateFrontend}: a picker target needs no screens of its own.
 * </p>
 *
 * {@snippet :
 *
 * Notebook errands = Notebook.builder().title("Errands").owner("alice").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "USER")
@OwnedBy(value = "owner", sharedRoles = "ADMIN")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public class Notebook implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The notebook's title, which is what a picker shows for it. */
    @NotBlank
    private final String title;

    /** The subject the notebook belongs to; {@code null} means shared. */
    @Nullable
    private final String owner;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Notebook notebook)) {

            return false;
        }
        return id != null && Objects.equals(id, notebook.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
