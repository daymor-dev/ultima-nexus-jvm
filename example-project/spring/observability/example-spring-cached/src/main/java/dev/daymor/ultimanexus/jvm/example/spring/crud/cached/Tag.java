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

package dev.daymor.ultimanexus.jvm.example.spring.crud.cached;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Cached;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Tag entity showcasing response caching in isolation.
 *
 * <p>
 * {@link Cached} opts the entity into both the JPA second-level cache and the
 * Spring application cache with framework defaults, so every by-id read
 * short-circuits the database round-trip and each write evicts the affected
 * entry — a near-perfect fit for read-heavy, write-rare reference data, with
 * nothing else in the app to distract from the cache feature.
 * </p>
 *
 * {@snippet :
 *
 * Tag tag = new Tag(null, "urgent");
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The tag label (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@Cached
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Tag(@Nullable UUID id, String label) {}
