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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto;

import java.io.Serial;
import java.util.UUID;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * User-supplied response DTO for the {@code Discount} entity, declared
 * as the {@code response} attribute on
 * {@code Discount}'s {@code @GenerateDto}. The framework skips
 * emitting its own {@code DiscountResponse} and wires this record
 * through the generated mapper and output adapters.
 *
 * <p>
 * Implements {@link Identifiable} so downstream framework code that
 * binds {@code M extends Identifiable&lt;I&gt;} accepts the user
 * record without further adaptation.
 * </p>
 *
 * @param  id      The unique identifier.
 * @param  code    The discount code.
 * @param  percent The discount percent.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record DiscountResponse(UUID id, String code, Double percent) implements Identifiable<UUID> {

    /** Serialization identifier. */
    @Serial
    private static final long serialVersionUID = 1L;
}
