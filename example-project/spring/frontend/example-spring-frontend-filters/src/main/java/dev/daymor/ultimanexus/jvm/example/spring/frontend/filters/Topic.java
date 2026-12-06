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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.filters;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * What a bulletin is about. A bulletin links any number of topics, and the bulletin list filters by them, listing
 * each topic by its name.
 *
 * {@snippet :
 *
 * Topic weather = new Topic(null, "Weather");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The topic's name, which the bulletin list's topic filter shows.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack
@GenerateTests
public record Topic(@Nullable UUID id, @NotBlank String name) {}
