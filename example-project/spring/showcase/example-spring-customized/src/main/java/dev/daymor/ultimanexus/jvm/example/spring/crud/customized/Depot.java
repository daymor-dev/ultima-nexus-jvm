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
 * Depot entity showcasing single-backend frontend selection with a custom route:
 * Vaadin only, mounted at an overridden path.
 *
 * <p>
 * {@code @GenerateFrontend(backends = "vaadin", route = "admin/depots")}
 * restricts generation to the Vaadin {@code DepotListView} / {@code DepotFormView}
 * pair mounted at {@code admin/depots} (rather than the derived {@code depots}),
 * and emits no htmx controller. This is the rich-UI single-renderer choice for an
 * internal admin screen at a bespoke location.
 * </p>
 *
 * {@snippet :
 *
 * Depot depot = Depot.builder().label("Overview").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateFrontend(backends = "vaadin", route = "admin/depots")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public class Depot implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The depot label. */
    @NotBlank
    private final String label;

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

        if (!(other instanceof final Depot depot)) {

            return false;
        }
        return id != null && id.equals(depot.id);
    }

    @Override
    public int hashCode() {

        return Objects.hashCode(id);
    }
}
