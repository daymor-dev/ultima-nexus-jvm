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

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * Reactive entity carrying the cross-cutting concern the rest of this example
 * leaves to the blocking stack: authorization.
 *
 * <p>
 * Security had a servlet implementation long before it had a reactive one, and
 * the two are enforced by unrelated machinery: a servlet {@code
 * SecurityFilterChain} reading a {@code JwtDecoder} there, a {@code
 * SecurityWebFilterChain} reading a {@code ReactiveJwtDecoder} here. Declaring
 * {@code @Secured} on a reactive entity is what makes that reactive half run
 * rather than merely exist — and, because the chain is application-wide, it is
 * also what proves every other suite in this example authenticates.
 * </p>
 *
 * <p>
 * One neighbouring concern is deliberately absent, and the processor rejects it
 * rather than accepting an annotation nothing would honour: {@code @Observed}
 * times a method's return, which on a reactive service is a publisher handed
 * back before any work runs. Multi-tenancy is not one of them; the
 * {@code example-spring-tenancy-reactive} example serves tenant-scoped entities
 * over R2DBC.
 * </p>
 *
 * {@snippet :
 *
 * Consignment consignment = Consignment.builder().reference("CN-1").carrier("ACME").build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The consignment reference (non-nullable).
 * @param  carrier   The carrier handling the consignment (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests
@ExposeReactiveRest
@PersistR2dbc
@Secured(readRoles = "USER", writeRoles = "ADMIN")
public record Consignment(@Nullable UUID id, String reference, String carrier) {}
