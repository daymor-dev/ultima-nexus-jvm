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

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Badge entity whose only attachments are a picture and the renditions derived from it.
 *
 * <p>
 * Unlike {@link Ticket}, no plain file sits beside the picture, so the generated screens get no file
 * section at all. The picture is still uploaded from the detail screen, which therefore takes the
 * platform's file picker just as an entity with file sections does.
 * </p>
 *
 * {@snippet :
 *
 * Badge badge = Badge.builder().name("first responder").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateClient(service = "badge", pages = true)
@GenerateFrontend(backends = "compose", offline = true)
@GenerateTests
@StoreFile(name = "artwork", contentTypes = {
    "image/png", "image/jpeg", "image/webp"
}, maxSize = "5MB", single = true)
@StoreFile(
    name = "artworkThumbnail",
    derivedFrom = "artwork",
    image = @ImageRenditions(aspect = "1:1", sizes = Badge.THUMBNAIL_WIDTH))
public class Badge implements Identifiable<UUID> {

    /** The width of the artwork thumbnail a list row shows. */
    static final int THUMBNAIL_WIDTH = 144;

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The badge's name. */
    @NotBlank
    private final String name;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Badge badge)) {

            return false;
        }
        return id != null && Objects.equals(id, badge.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
