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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Cached;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A tenant-scoped support ticket written as a class rather than a record.
 *
 * <p>
 * The tenant column lives on the generated entity only; the domain type carries no tenant field, so the generated
 * mapper leaves it to the tenant layer instead of reading or writing it.
 * </p>
 *
 * <p>
 * It is {@code @Cached} with the service tier on. The tenant confinement runs in the persistence layer, below the
 * service, so the cache is never asked which tenant may read a ticket: the service asks the persistence layer, which
 * applies the confinement, on every read, and serves only the ticket's payload from the cache. A ticket another
 * tenant has just read is still {@code 404} to this one. The replies carry a {@code private} {@code Cache-Control}
 * header that varies on the tenant header.
 * </p>
 *
 * {@snippet :
 *
 * Ticket ticket = Ticket.builder().subject("Printer is on fire").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@TenantScoped
@Cached
public class Ticket implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** What the ticket is about. */
    @NotBlank
    private final String subject;

    @Override
    public boolean equals(final @Nullable Object object) {

        if (this == object) {

            return true;
        }

        if (!(object instanceof final Ticket ticket)) {

            return false;
        }
        return id != null && Objects.equals(id, ticket.id);
    }

    @Override
    public int hashCode() {

        return Objects.hash(id);
    }
}
