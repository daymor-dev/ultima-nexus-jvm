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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Id;

/**
 * Showcase of strongly-typed identifiers (DDD-style typed IDs)
 * implemented via {@code @Id(stronglyTyped = true)} and via
 * zero-annotation auto-detection of a user-supplied
 * single-component id record.
 *
 * <p>
 * A strongly-typed id prevents cross-entity id confusion at
 * compile time (a {@code CustomerId} cannot be passed where a
 * {@code TicketId} is expected). Under the hood the framework
 * emits a JPA {@code @Embeddable} wrapper and references it on
 * the entity as {@code @EmbeddedId} — this is the 2026
 * Hibernate-7 recommendation because the JPA specification
 * forbids {@code AttributeConverter} on {@code @Id} fields.
 * </p>
 *
 * <p>
 * Two flavours are demonstrated here:
 * </p>
 * <ul>
 * <li><b>Explicit</b>: {@link Ticket} uses
 * {@code @Id(stronglyTyped = true)}. The framework emits both
 * the plain domain record {@code TicketId} and the JPA wrapper
 * {@code TicketIdEmbeddable}. The entity uses
 * {@code @EmbeddedId TicketIdEmbeddable id}.</li>
 * <li><b>Zero-annotation</b>: {@link Customer} uses a user-written
 * {@link CustomerId} record as the id type. The framework leaves
 * the user's record untouched and only emits the JPA wrapper
 * {@code CustomerIdEmbeddable}, following the same "user writes
 * the plain type, framework emits the JPA-aware counterpart"
 * philosophy as {@code @GenerateEntity} itself.</li>
 * </ul>
 *
 * {@snippet :
 *
 * // Explicit:
 * @GenerateEntity
 * @Id(stronglyTyped = true)
 * public record Ticket(@Nullable UUID id, String subject) {}
 * // Generates: TicketId (plain record), TicketIdEmbeddable
 * // (@Embeddable), TicketEntity (with @EmbeddedId).
 *
 * // Zero-annotation:
 * public record CustomerId(UUID value) {}
 *
 * @GenerateEntity
 * public record Customer(@Nullable CustomerId id, String name) {}
 * // User's CustomerId is left alone. Framework emits only
 * // CustomerIdEmbeddable and CustomerEntity(@EmbeddedId).
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StronglyTypedIdShowcase {

    private StronglyTypedIdShowcase() {

        // Not instantiable
    }

    /**
     * Entity with an explicit strongly-typed id. Generates a
     * {@code TicketId} domain record plus a
     * {@code TicketIdEmbeddable} JPA wrapper.
     *
     * @param id      the generated identifier
     * @param subject the ticket subject
     */
    @GenerateEntity
    @Id(stronglyTyped = true)
    public record Ticket(@Nullable UUID id, String subject) {}

    /**
     * Entity whose id type is a user-written 1-component record.
     * The framework leaves {@link CustomerId} alone and only
     * emits the JPA embeddable
     * {@code CustomerIdEmbeddable}.
     *
     * @param id   the typed identifier (user-supplied record)
     * @param name the customer name
     */
    @GenerateEntity
    public record Customer(@Nullable CustomerId id, String name) {}

    /**
     * User-written typed id for {@link Customer}.
     *
     * @param value the underlying value
     */
    public record CustomerId(UUID value) {}

    /**
     * Strongly-typed id driven through the full CRUD stack under the
     * {@code SINGLE} DTO topology.
     *
     * <p>
     * {@code @GenerateDto(mode = SINGLE)} emits one combined
     * {@code VoucherModel} / {@code VoucherDto} pair carrying the id.
     * Because the wire DTO is the flat user-facing type, the generated
     * {@code VoucherEntityMapper} bridges the flat {@code UUID} to the
     * {@code @EmbeddedId VoucherIdEmbeddable} the entity and repository
     * use — so the REST surface is the flat {@code "id": "<uuid>"}, while
     * persistence stays strongly typed.
     * </p>
     *
     * @param id   the strongly-typed identifier (client-supplied)
     * @param code the voucher code
     */
    @GenerateStack
    @GenerateDto(mode = GenerateDtoMode.SINGLE)
    @GenerateTests
    @Id(stronglyTyped = true)
    public record Voucher(@Nullable UUID id, @NotBlank String code) {}
}
