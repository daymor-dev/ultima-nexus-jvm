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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.ExposeStream;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Groupable;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A parcel a courier carries, showing the grouped aggregate surface on the
 * reactive stack.
 *
 * <p>
 * {@code @Queryable(aggregate = true)} publishes {@code GET /api/parcels/aggregate}
 * on the generated WebFlux controller, answered by R2DBC with one
 * {@code SELECT … GROUP BY} per request: {@code ?aggregate=count()&groupBy=depot}
 * counts the parcels per depot, {@code ?aggregate=weight.sum()} totals their
 * weight, and every filter parameter the listing and {@code /count} accept narrows
 * the aggregate too. {@link Groupable} and {@link Aggregatable} are the allowlists:
 * a projection or grouping on any other field is refused.
 * </p>
 *
 * <p>
 * The parcel is owned by its courier, so the aggregate narrows on the caller's
 * rows like the listing does — a total never covers parcels the caller may not
 * read.
 * </p>
 *
 * <p>
 * It also publishes its lifecycle events ({@link Events}). An owned entity's
 * endpoints call the writes that take the caller's scope, so those are the writes
 * that publish: a create, an update or a delete the caller may not make writes
 * nothing and announces nothing.
 * </p>
 *
 * <p>
 * Its change feed ({@link ExposeStream}) is narrowed the same way: {@code GET /api/parcels/stream} delivers a
 * courier only the changes to the parcels they may read.
 * </p>
 *
 * {@snippet :
 *
 * Parcel parcel = new Parcel(null, "PCL-1", "North", 12, "courier-7");
 * }
 *
 * @param  id      The unique identifier.
 * @param  label   The parcel label (filterable).
 * @param  depot   The depot the parcel is sorted at (groupable).
 * @param  weight  The parcel weight in kilograms (aggregatable).
 * @param  courier The courier the parcel belongs to; {@code null} means shared.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@ExposeStream
@PersistR2dbc
@Queryable(filterable = true, count = true, aggregate = true)
@Secured(readRoles = "COURIER", writeRoles = "COURIER")
@OwnedBy(value = "courier", sharedRoles = "DISPATCHER")
@Events
@GenerateTests
public record Parcel(
    @Nullable UUID id, String label, @Groupable String depot, @Aggregatable int weight, @Nullable String courier) {}
