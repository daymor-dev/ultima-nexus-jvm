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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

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
 * A topic the notes are filed under, served on the reactive stack with generated test suites.
 *
 * <p>
 * This application carries the servlet API at runtime (the tenancy configuration brings it) and its test class path
 * carries Spring MVC, so a test left to detect the web stack would start a servlet server the application has no
 * factory for. The generated suites name the reactive stack themselves, and this entity's suites run in that
 * setting.
 * </p>
 *
 * {@snippet :
 *
 * Topic topic = new Topic(null, "weather");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The topic name (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Secured(readRoles = "USER", writeRoles = "USER")
@GenerateTests
public record Topic(@Nullable UUID id, String name) {}
