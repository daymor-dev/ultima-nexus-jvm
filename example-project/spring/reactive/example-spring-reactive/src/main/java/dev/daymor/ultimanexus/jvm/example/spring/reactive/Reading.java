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

import dev.daymor.ultimanexus.jvm.annotation.ApiMeta;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;

/**
 * Domain record persisted reactively through the R2DBC output adapter and
 * exposed over a non-blocking Spring WebFlux REST surface.
 *
 * <p>
 * {@link PersistR2dbc} routes the generated entity through Spring Data
 * R2DBC's {@code R2dbcEntityTemplate} (a plain {@code @Table} POJO, no ORM)
 * and {@link ExposeReactiveRest} emits a reactive {@code @RestController}
 * whose endpoints return {@code Mono} / {@code Flux}. The same annotated
 * record drives the reactive persistence adapter, the reactive application
 * service, and the reactive controller end to end — proving the framework's
 * ports are no more blocking-shaped than they are ORM-shaped.
 * </p>
 *
 * <p>
 * It also shows the reactive OpenAPI surface: {@code @ApiMeta} names the operation group, summarises the
 * operations and deprecates the entity, so the specification flags every operation deprecated and the live
 * responses carry the RFC 9745 {@code Deprecation}, RFC 8594 {@code Sunset} and RFC 8288 {@code Link} headers;
 * {@code ReadingOpenApiFT} proves both.
 * </p>
 *
 * {@snippet :
 *
 * Reading reading = Reading.builder().sensor("SENSOR-1").build();
 * }
 *
 * @param  id     The unique identifier.
 * @param  sensor The sensor reference (non-nullable).
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ApiMeta(
    summary = "Sensor readings",
    description = "Readings reported by the field sensors.",
    tags = "Sensors",
    deprecated = true,
    deprecatedSince = "2026-06-01",
    sunsetAt = "2026-12-31",
    replacedBy = "https://api.example.com/v2/readings")
@ExposeReactiveRest
@PersistR2dbc
public record Reading(@Nullable UUID id, String sensor) {}
