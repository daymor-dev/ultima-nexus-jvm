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

package dev.daymor.ultimanexus.jvm.example.spring.crud.frontendgroup;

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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Portal entity composing a generated frontend with a generated typed client.
 *
 * <p>
 * The same entity carries {@link GenerateFrontend} — rendering its CRUD
 * views on Vaadin and htmx over the in-process service — and
 * {@link GenerateClient}, generating a {@code PortalClient} for its own
 * REST API. It shows the full-UI and client-bound frontend surfaces
 * coexisting on one entity, alongside the {@code Dashboard} page in the
 * same application.
 * </p>
 *
 * {@snippet :
 *
 * Portal portal = Portal.builder().name("customer-portal").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateFrontend
@GenerateClient(service = "portal")
@GenerateTests
public class Portal implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The portal name. */
    @NotBlank
    private final String name;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Portal portal)) {

            return false;
        }
        return id != null && Objects.equals(id, portal.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
