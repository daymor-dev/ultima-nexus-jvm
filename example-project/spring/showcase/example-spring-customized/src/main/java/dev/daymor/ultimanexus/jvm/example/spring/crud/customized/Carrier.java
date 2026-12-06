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

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.profile.LogisticsCrudApi;

/**
 * Carrier showcasing a profile the application declares for itself.
 *
 * <p>
 * The record carries no framework annotation: {@link LogisticsCrudApi}, an
 * annotation in this application's own package, stands for the stack,
 * filtering, security, observability and test generation it gets. The
 * generated functional suite exercising {@code /carriers} is the proof that the
 * profile was resolved.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/carriers as ADMIN → 201; GET /api/carriers/count as USER → the carrier count
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The carrier's trading name (non-nullable).
 * @param  scac The carrier's four-letter Standard Carrier Alpha Code (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@LogisticsCrudApi
public record Carrier(@Nullable UUID id, @NotBlank String name, @NotBlank String scac) {}
