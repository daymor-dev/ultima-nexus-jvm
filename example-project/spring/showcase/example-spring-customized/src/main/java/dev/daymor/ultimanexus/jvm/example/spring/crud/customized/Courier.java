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

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record whose writes are driven from the command line, with no REST
 * surface.
 *
 * <p>
 * Naming {@link ExposeCli} as the entity's input transport replaces the
 * conventional REST default, so {@code @GenerateStack} generates the inner
 * use-case core (service, output port, JPA persistence adapter) with a
 * {@code CourierCli} command group as its only transport — one subcommand per
 * write operation ({@code courier save}, {@code courier update}, ...), each
 * rebuilding the model from a JSON body argument and calling the same use case a
 * controller would. Persistence stays the default JPA output, so a command-line
 * invocation drives a real database write; there is no {@code CourierController}.
 * </p>
 *
 * {@snippet :
 *
 * Courier courier = Courier.builder().reference("C-001").build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The courier reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeCli(command = "courier")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Courier(@Nullable UUID id, String reference) {}
