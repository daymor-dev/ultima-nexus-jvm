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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CompositeKey;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Per-region configuration value keyed by a composite primary key.
 *
 * <p>
 * {@code country} and {@code region} together form the entity's identity
 * (a JPA {@code @EmbeddedId}), so the generator emits a
 * {@code RegionSettingId} embeddable and propagates it through the whole
 * CRUD stack. The composite identity is bound on the REST path as a single
 * delimiter-joined segment: {@code GET /region-settings/{country:region}}
 * (for example {@code /region-settings/JP:KANTO}), parsed by a generated
 * {@code Converter<String, RegionSettingId>}.
 * </p>
 *
 * {@snippet :
 *
 * RegionSettingId id = RegionSettingId.builder().country("JP").region("KANTO").build();
 * }
 *
 * @param  country The ISO country code (first key component).
 * @param  region  The region code within the country (second key
 *                 component).
 * @param  value   The configuration value.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record RegionSetting(@CompositeKey String country, @CompositeKey String region, @Nullable String value) {}
