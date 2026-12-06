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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * DeliveryNote entity showcasing generated frontend views over the default
 * service-bound data access.
 *
 * <p>
 * A bare {@code @GenerateStack} produces the full CRUD stack, and
 * {@link GenerateFrontend} additionally emits both a Vaadin
 * {@code DeliveryNoteListView} / {@code DeliveryNoteFormView} pair and an htmx
 * {@code DeliveryNoteHtmxController}, each bridging to the generated
 * {@code DeliveryNoteService} through the neutral data-accessor seam. No
 * {@code backends} are named, so both renderers emit; no {@code route}
 * override is given, so the views mount at the entity's derived route.
 * </p>
 *
 * {@snippet :
 *
 * DeliveryNote deliveryNote = DeliveryNote.builder().title("Hello").body("World").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateFrontend
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public class DeliveryNote implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** Maximum allowed length of the deliveryNote {@code title}. */
    private static final int TITLE_MAX_LENGTH = 255;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The deliveryNote title. */
    @NotBlank
    @Size(max = TITLE_MAX_LENGTH)
    private final String title;

    /** The deliveryNote body. */
    @NotBlank
    private final String body;

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }

    @Override
    public boolean equals(final Object other) {

        if (this == other) {

            return true;
        }

        if (!(other instanceof final DeliveryNote deliveryNote)) {

            return false;
        }
        return id != null && id.equals(deliveryNote.id);
    }

    @Override
    public int hashCode() {

        return Objects.hashCode(id);
    }
}
