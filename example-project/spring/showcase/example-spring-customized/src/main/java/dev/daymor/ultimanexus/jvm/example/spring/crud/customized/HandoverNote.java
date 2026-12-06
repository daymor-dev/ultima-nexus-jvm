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

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * HandoverNote entity showcasing single-backend frontend selection: htmx only.
 *
 * <p>
 * {@code @GenerateFrontend(backends = "htmx")} restricts generation to the
 * server-rendered htmx {@code HandoverNoteHtmxController} and its shared data accessor;
 * no Vaadin {@code HandoverNoteListView} / {@code HandoverNoteFormView} pair is emitted. This is
 * the realistic single-renderer choice for an application that serves only
 * lightweight server-rendered pages.
 * </p>
 *
 * {@snippet :
 *
 * HandoverNote handoverNote = HandoverNote.builder().subject("Standup notes").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateFrontend(backends = "htmx")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public class HandoverNote implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The handoverNote subject. */
    @NotBlank
    private final String subject;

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

        if (!(other instanceof final HandoverNote handoverNote)) {

            return false;
        }
        return id != null && id.equals(handoverNote.id);
    }

    @Override
    public int hashCode() {

        return Objects.hashCode(id);
    }
}
