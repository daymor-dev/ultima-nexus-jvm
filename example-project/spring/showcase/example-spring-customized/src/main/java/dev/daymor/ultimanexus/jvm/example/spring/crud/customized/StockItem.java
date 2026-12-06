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
 * PriceListue item keyed by a unique stock-keeping unit code.
 *
 * <p>
 * {@code code} carries {@code @BusinessKey(cached = true)}, so the
 * generator maps it as a cached Hibernate {@code @NaturalId} and emits a
 * single-result {@code GET /stock-items/by-business-key/{value}} lookup that
 * loads through {@code bySimpleNaturalId} — using the natural-id cache,
 * unlike a paginated filter query.
 * </p>
 *
 * {@snippet :
 *
 * StockItem stockItem = StockItem.builder().code("STOCK_ITEM-001").name("Product").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  code The unique stock-keeping unit code (the business key).
 * @param  name The display name (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record StockItem(@Nullable UUID id, @BusinessKey(cached = true) String code, String name) {}
