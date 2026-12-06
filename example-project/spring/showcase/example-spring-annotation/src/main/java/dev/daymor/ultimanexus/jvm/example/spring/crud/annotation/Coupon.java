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
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Id;

/**
 * Coupon showcasing a strongly-typed identifier driven end-to-end
 * through the full CRUD stack.
 *
 * <p>
 * {@code @Id(stronglyTyped = true)} maps the {@code UUID} id as a
 * single-component {@code @EmbeddedId} record ({@code CouponIdEmbeddable}).
 * The framework generates the plain {@code CouponId} domain record (for
 * the consumer's own use), the JPA embeddable record, the
 * {@code Converter<String, CouponIdEmbeddable>} that binds the path
 * variable, and the repository / output port / service / input adapter /
 * controller — the embeddable is the identifier type end-to-end, exactly
 * like a single-component composite key. Under the {@code NONE} DTO
 * topology the entity is the wire shape, so no domain↔DTO mapper is
 * generated and the embeddable never needs a bridge.
 * </p>
 *
 * <p>
 * The typed id is supplied by the client — the JPA specification forbids
 * {@code AttributeConverter} on {@code @Id} fields and Hibernate does not
 * auto-generate an {@code @EmbeddedId} inner column, so an
 * {@code @EmbeddedId} identifier is always assigned, not generated. The
 * embeddable is a single-component record that round-trips as a nested
 * {@code {"value": ...}} object in both Jackson and DSL-JSON natively
 * (no serializer-specific annotation): the REST surface is
 * {@code GET|PUT|DELETE /coupons/{uuid}} (a single plain path segment,
 * identical to a normal entity) with the id carried in the create body
 * under {@code "id": {"value": "<uuid>"}}.
 * </p>
 *
 * {@snippet :
 *
 * // POST /coupons  with  {"id":{"value":"<uuid>"}, "code":"SUMMER"}
 * // GET  /coupons/<uuid>
 * }
 *
 * @param  id   the strongly-typed identifier (client-supplied)
 * @param  code the coupon code
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true)
@Id(stronglyTyped = true)
public record Coupon(@Nullable UUID id, @NotBlank String code) {}
