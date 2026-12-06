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

package dev.daymor.ultimanexus.jvm.example.spring.crud.patch;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Patch;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Coupon entity showcasing partial updates in isolation.
 *
 * <p>
 * {@link Patch} weaves a {@code PATCH_BY_ID} endpoint into the generated
 * {@code CouponController} that accepts all three patch wire formats — the
 * legacy partial-DTO merge, RFC 7396 JSON Merge Patch (with {@code null}-valued
 * deletion semantics), and RFC 6902 JSON Patch (with {@code op:test}
 * preconditions) — with nothing else in the app to distract from the patch
 * feature.
 * </p>
 *
 * {@snippet :
 *
 * Coupon coupon = new Coupon(null, "SAVE10", 10.0);
 * }
 *
 * @param  id      The unique identifier.
 * @param  code    The coupon code (non-nullable).
 * @param  percent The discount percentage (positive).
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Patch
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Coupon(@Nullable UUID id, @NotBlank String code, @Positive Double percent) {}
