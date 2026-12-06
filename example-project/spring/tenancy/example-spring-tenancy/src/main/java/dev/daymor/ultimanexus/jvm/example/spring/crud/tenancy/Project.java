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

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A second tenant-scoped entity, proving multiple {@code @TenantScoped}
 * entities coexist in one multi-tenant application.
 *
 * <p>
 * Like {@link Note}, the generator emits a Hibernate {@code @TenantId}
 * column on {@code ProjectEntity}; both entities share the
 * application-wide tenant runtime and are isolated independently.
 * </p>
 *
 * {@snippet :
 *
 * Project project = Project.builder().name("apollo").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The project name (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@TenantScoped
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Project(@Nullable UUID id, String name) {}
