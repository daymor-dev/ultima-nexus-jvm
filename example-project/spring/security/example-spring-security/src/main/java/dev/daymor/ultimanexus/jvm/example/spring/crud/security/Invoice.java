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

package dev.daymor.ultimanexus.jvm.example.spring.crud.security;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.SecuredCrudApi;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Invoice entity declaring its whole secured stack through one bundling
 * annotation.
 *
 * <p>
 * {@link SecuredCrudApi} carries the full CRUD stack with filtering and
 * counting, authentication on every generated operation, and observability on
 * the generated service. No role is named, so any authenticated caller may read
 * and write while an anonymous one is refused.
 * </p>
 *
 * {@snippet :
 *
 * Invoice invoice = new Invoice(null, "INV-2026-0042");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The invoice reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@SecuredCrudApi
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Invoice(@Nullable UUID id, String reference) {}
