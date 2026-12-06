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

package dev.daymor.ultimanexus.jvm.example.spring.crud.frontend;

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
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Depot entity showcasing a generated frontend in isolation.
 *
 * <p>
 * With {@link GenerateStack} providing the backend in the same
 * application, {@link GenerateFrontend} makes the generator render this
 * entity's CRUD views on both the Vaadin (full-page) and htmx (partial)
 * backends, bound to the in-process service — the mono-repo topology,
 * backend and UI in one deployable. Nothing else in the app distracts
 * from the frontend feature.
 * </p>
 *
 * <p>
 * A depot's {@code photo} is rendered by the server into the {@code photoThumbnail}
 * set, and both renderers lead each list row with it: the Vaadin grid and the htmx
 * table draw an image offering every rendition as a {@code srcset}, so the browser
 * fetches the smallest one that stays sharp at the thumbnail's size.
 * </p>
 *
 * {@snippet :
 *
 * Depot depot = Depot.builder().name("north-hub").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateFrontend
@GenerateTests
@StoreFile(name = "photo", contentTypes = {
    "image/png", "image/jpeg", "image/webp"
}, maxSize = "10MB", single = true)
@StoreFile(name = "photoThumbnail", derivedFrom = "photo", image = @ImageRenditions(aspect = "4:3", sizes = {
    Depot.PHOTO_SMALL_WIDTH, Depot.PHOTO_LARGE_WIDTH
}))
public class Depot implements Identifiable<UUID> {

    /** The width of the photo thumbnail a list row shows. */
    static final int PHOTO_SMALL_WIDTH = 96;

    /** The width of the photo thumbnail on a high-density screen. */
    static final int PHOTO_LARGE_WIDTH = 192;

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The depot name. */
    @NotBlank
    private final String name;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Depot depot)) {

            return false;
        }
        return id != null && Objects.equals(id, depot.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
