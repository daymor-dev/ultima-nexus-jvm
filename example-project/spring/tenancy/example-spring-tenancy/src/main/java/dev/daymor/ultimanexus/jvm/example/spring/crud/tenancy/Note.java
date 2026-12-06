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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A tenant-scoped note that publishes asynchronous domain events —
 * row-level multi-tenancy (the default {@code @TenantScoped} strategy)
 * combined with {@code @Events(async = true)}.
 *
 * <p>
 * The generator emits a Hibernate {@code @TenantId tenantId} column on
 * {@code NoteEntity}; Hibernate populates it from the request's tenant
 * on insert and filters every read by it, so no two tenants ever see
 * one another's notes through the generated controller.
 * </p>
 *
 * <p>
 * {@code @Events(async = true)} makes each write publish a domain event
 * delivered after commit on the framework's event executor. The tenant
 * the write ran under is restored on that off-thread delivery, so an
 * {@code @OnEntityEvent} listener resolves the same tenant — proved by
 * {@code NoteTenantEventRecorder} and {@code NoteTenantEventFT}.
 * </p>
 *
 * {@snippet :
 *
 * Note note = Note.builder().text("hello").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  text The note text (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped
@Events(async = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Note(@Nullable UUID id, String text) {}
