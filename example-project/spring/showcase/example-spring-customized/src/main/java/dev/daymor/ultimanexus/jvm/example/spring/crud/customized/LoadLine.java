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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A single line of a {@link LoadPlan}, generating its own DTO.
 *
 * <p>
 * Because this type requests
 * {@link GenerateDtoMode#SINGLE}, its generated entity is emitted
 * into the {@code persistence} sub-package rather than alongside
 * the source record. It is the target of {@link LoadPlan}'s
 * relationship, which makes the pair the showcase for a
 * relationship whose target relocates its entity — the referencing
 * side must name the target in the package the target actually
 * emits into.
 * </p>
 *
 * {@snippet :
 *
 * LoadLine loadLine = new LoadLine(null, "PALLET-01", 12);
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The load-line reference (non-nullable).
 * @param  quantity  The number of units on this line.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record LoadLine(@Nullable UUID id, String reference, int quantity) {}
