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
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Warehouse entity showcasing generated frontend views over a variety of scalar
 * field types.
 *
 * <p>
 * Where {@code DeliveryNote} shows the text-only path, {@code Warehouse} exercises the
 * form write path's type coercion: a {@code long} quantity, a
 * {@link BigDecimal} price, and a {@code boolean} availability flag are each
 * parsed from their submitted string form back into the typed builder on both
 * the Vaadin and htmx backends. A bare {@link GenerateFrontend} emits both
 * renderers at the entity's derived route.
 * </p>
 *
 * {@snippet :
 *
 * Warehouse warehouse
 *     = Warehouse.builder().name("Product").quantity(3L).price(new BigDecimal("9.99")).available(true).build();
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
public class Warehouse implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The warehouse name. */
    @NotBlank
    private final String name;

    /** The stocked quantity, coerced from its submitted string form. */
    private final Long quantity;

    /** The unit price, coerced from its submitted string form. */
    @Positive
    private final BigDecimal price;

    /** Whether the warehouse is available, coerced from its submitted string form. */
    private final Boolean available;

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

        if (!(other instanceof final Warehouse warehouse)) {

            return false;
        }
        return id != null && id.equals(warehouse.id);
    }

    @Override
    public int hashCode() {

        return Objects.hashCode(id);
    }
}
