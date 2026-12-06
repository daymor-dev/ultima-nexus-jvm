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

import dev.daymor.ultimanexus.jvm.annotation.Check;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A pallet whose weight the database itself limits.
 *
 * <p>
 * The {@code @Check} is enforced by the table the generated migration
 * creates, with no Bean Validation peer — so a pallet over the limit passes
 * the request's validation and is refused by the store, which the framework
 * answers {@code 400} rather than {@code 500}. Each {@link Carton} must sit on
 * a pallet, so a pallet still carrying one cannot be deleted: the store's
 * refusal is answered {@code 409}.
 * </p>
 *
 * {@snippet :
 *
 * Pallet pallet = new Pallet(null, "PAL-1", 400);
 * }
 *
 * @param  id       The unique identifier.
 * @param  label    The pallet label.
 * @param  weightKg The loaded weight, at most 1000 kg.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Pallet(
    @Nullable UUID id, String label,
    @Check(name = "chk_pallet_weight", expression = "weight_kg <= 1000") int weightKg) {}
