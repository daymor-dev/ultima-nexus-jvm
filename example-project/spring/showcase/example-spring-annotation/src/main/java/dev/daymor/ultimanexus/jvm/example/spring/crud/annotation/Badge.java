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

import dev.daymor.ultimanexus.jvm.annotation.DtoNaming;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * Badge showcasing custom DTO naming on the {@code SPLIT} topology.
 *
 * <p>
 * {@link DtoNaming} renames the generated boundary types without changing
 * their shape: the writable fields travel in a {@code BadgeCommand} and the
 * full read model in a {@code BadgeView}, instead of the default
 * {@code BadgeRequest} / {@code BadgeResponse}. Every generated layer — mapper,
 * input adapter, controller — and the generated test suites resolve the
 * renamed types, so the REST surface under {@code /badges} is unchanged.
 * </p>
 *
 * {@snippet :
 *
 * // POST /badges  with  {"label":"Early adopter"}
 * // GET  /badges/<uuid>
 * }
 *
 * @param  id    the unique identifier, server-allocated on create
 * @param  label the badge label
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto
@DtoNaming(requestSuffix = "Command", responseSuffix = "View")
@GenerateStack
@GenerateTests(performance = true)
public record Badge(@Nullable UUID id, @NotBlank String label) {}
