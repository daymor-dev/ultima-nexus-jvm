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

import dev.daymor.ultimanexus.jvm.annotation.FrontendDataAccess;
import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * CustomerPortal entity showcasing the multi-repo frontend binding: generated views that
 * reach their data over the generated typed client rather than the in-process
 * service.
 *
 * <p>
 * {@code @GenerateFrontend(dataAccess = CLIENT)} binds the generated
 * {@code CustomerPortalFrontendDataAccessor} to the {@link GenerateClient}-generated
 * {@code CustomerPortalClient} over the neutral {@code ClientTransport}, so the same
 * Vaadin and htmx views run in a frontend deployable that talks to a remote
 * backend. The client is required — hence the paired {@code @GenerateClient} —
 * and the views render identically to the service-bound case.
 * </p>
 *
 * {@snippet :
 *
 * CustomerPortal customerPortal = CustomerPortal.builder().name("Customer customerPortal").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateClient(service = "customerPortal")
@GenerateFrontend(dataAccess = FrontendDataAccess.CLIENT)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public class CustomerPortal implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The customerPortal name. */
    @NotBlank
    private final String name;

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

        if (!(other instanceof final CustomerPortal customerPortal)) {

            return false;
        }
        return id != null && id.equals(customerPortal.id);
    }

    @Override
    public int hashCode() {

        return Objects.hashCode(id);
    }
}
