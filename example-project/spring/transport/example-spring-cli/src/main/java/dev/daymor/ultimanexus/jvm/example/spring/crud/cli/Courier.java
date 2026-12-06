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

package dev.daymor.ultimanexus.jvm.example.spring.crud.cli;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * Courier entity showcasing command-line access in isolation.
 *
 * <p>
 * Naming {@link ExposeCli} as the entity's input transport makes
 * {@code @GenerateStack} generate the inner CRUD stack (service, output port,
 * persistence adapter) with a {@code courier} command-line command as its only
 * transport — and no REST controller, since naming a transport replaces the
 * conventional REST default. The entity is driven from the shell, not over
 * HTTP, with nothing else in the app to distract from the CLI feature.
 * </p>
 *
 * <p>
 * Because the command line is the only transport, the generated suites cover the
 * unit tier and the persistence slice. No functional test or benchmark is emitted:
 * both drive an entity over HTTP, and this one publishes no endpoint.
 * </p>
 *
 * {@snippet :
 *
 * Courier courier = new Courier(null, "CR-1");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The courier reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true)
@ExposeCli(command = "courier")
public record Courier(@Nullable UUID id, String reference) {}
