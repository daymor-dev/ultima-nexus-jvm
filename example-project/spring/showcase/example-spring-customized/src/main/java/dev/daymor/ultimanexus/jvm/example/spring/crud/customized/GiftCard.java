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

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Discount giftCard keyed by a <em>compound</em> business key: the pair
 * {@code (campaign, serial)} is unique together.
 *
 * <p>
 * Both {@code campaign} and {@code serial} carry {@code @BusinessKey}, so
 * the generator maps them as a Hibernate compound {@code @NaturalId} and
 * emits a single-result, multi-segment
 * {@code GET /gift-cards/by-business-key/{campaign}/{serial}} lookup that
 * loads through {@code byNaturalId().using(...)} — a single resource,
 * unlike a paginated filter query. Each path segment is separately typed,
 * so Spring's conversion service coerces {@code serial} to
 * {@link Integer}.
 * </p>
 *
 * {@snippet :
 *
 * GiftCard giftCard = GiftCard.builder().campaign("SUMMER").serial(42).build();
 * }
 *
 * @param  id       The unique identifier.
 * @param  campaign The campaign code (first business-key component).
 * @param  serial   The per-campaign serial number (second business-key
 *                  component).
 * @param  amount   The discount amount.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record GiftCard(@Nullable UUID id, @BusinessKey String campaign, @BusinessKey Integer serial, Integer amount) {}
