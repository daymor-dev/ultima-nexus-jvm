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

package dev.daymor.ultimanexus.jvm.example.spring.transport.graphql;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;

/**
 * An order exposed over GraphQL rather than REST.
 *
 * <p>
 * {@link ExposeGraphQl} replaces the conventional REST surface, so this
 * entity is reachable only at {@code /graphql}: the generated schema
 * publishes {@code order} and {@code orders} queries, the three
 * mutations, and — because {@link Events} is present — an
 * {@code orderChanged} subscription pushing every committed change.
 * </p>
 *
 * <p>
 * {@code status} and {@code placedOn} cross the GraphQL input as a string
 * and an ISO date; the generated mutations bind the input to a class typed
 * like the entity, which converts both back to {@link OrderStatus} and
 * {@link LocalDate}.
 * </p>
 *
 * <p>
 * {@link Queryable} makes the {@code orders} query take a {@code filter}
 * argument — the same criteria the REST filter record carries, such as
 * {@code referenceStartsWith} — and publishes {@code orderCount(filter:)}
 * next to it, counting the rows that filter matches.
 * </p>
 *
 * <p>
 * The {@code customer} field is resolved by a generated
 * {@code @BatchMapping}: reading it across a page of orders costs one
 * query for the whole page rather than one per order.
 * </p>
 *
 * @param  id        the identifier, assigned on save.
 * @param  reference the order's business reference.
 * @param  status    where the order stands, sent over GraphQL as the
 *                   constant's name.
 * @param  placedOn  the day the order was placed, sent over GraphQL as an
 *                   ISO date.
 * @param  customer  the owning customer, resolved as a batched field.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@Events
@ExposeGraphQl
@Queryable(filterable = true)
@GenerateTests
public record Order(
    @Nullable UUID id, @NotBlank String reference, @Nullable OrderStatus status, @Nullable LocalDate placedOn,
    @Relationship @Nullable Customer customer) {}
